package io.el12stu.relamind.diary.application;

import io.el12stu.relamind.TestDatabase;
import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.persistence.DiaryRepository;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

class DiaryServiceIndexSyncTest {

    @Test
    void retainsFailedWorkAndRetriesIdempotently() {
        DiaryRepository repository = repository();
        VectorStore vectorStore = mock(VectorStore.class);
        doThrow(new IllegalStateException("offline")).doNothing().when(vectorStore).add(anyList());
        DiaryService service = service(repository, vectorStore);

        DiaryEntry entry = service.createDiary("Retry me", null, List.of());
        assertEquals(1, repository.pendingIndexOperations("configured-owner").size());
        assertEquals(1, repository.pendingIndexOperations("configured-owner").getFirst().attempts());

        assertEquals(1, service.retryPendingIndexOperations());
        assertTrue(repository.pendingIndexOperations("configured-owner").isEmpty());
        repository.enqueueIndexOperation("configured-owner", entry.id(), "UPSERT");
        assertEquals(1, service.retryPendingIndexOperations());
        verify(vectorStore, times(3)).add(anyList());
        verify(vectorStore, times(3)).delete(any(org.springframework.ai.vectorstore.filter.Filter.Expression.class));
    }

    @Test
    void updateAndDeleteOrderConvergesToCanonicalAbsence() {
        DiaryRepository repository = repository();
        VectorStore vectorStore = mock(VectorStore.class);
        DiaryService service = service(repository, vectorStore);
        DiaryEntry entry = service.createDiary("before", null, List.of());
        repository.update("configured-owner", entry.id(), "after", "calm", List.of("changed"));
        assertEquals("after", repository.findById("configured-owner", entry.id()).orElseThrow().content());

        repository.enqueueIndexOperation("configured-owner", entry.id(), "UPSERT");
        assertTrue(repository.delete("configured-owner", entry.id()));
        repository.enqueueIndexOperation("configured-owner", entry.id(), "DELETE");
        assertEquals(1, service.retryPendingIndexOperations());
        assertTrue(repository.findById("configured-owner", entry.id()).isEmpty());
        assertTrue(repository.pendingIndexOperations("configured-owner").isEmpty());
        verify(vectorStore, times(1)).add(anyList());
        verify(vectorStore, times(2)).delete(any(org.springframework.ai.vectorstore.filter.Filter.Expression.class));
    }

    @Test
    void newServiceInstanceReplaysPendingWorkAndRebuildRemovesStaleOwnerDocuments() {
        DiaryRepository repository = repository();
        VectorStore failingStore = mock(VectorStore.class);
        doThrow(new IllegalStateException("offline")).when(failingStore).add(anyList());
        DiaryService firstProcess = service(repository, failingStore);
        DiaryEntry entry = firstProcess.createDiary("canonical", null, List.of());

        VectorStore recoveredStore = SimpleVectorStore.builder(new FixedEmbeddingModel()).build();
        UUID staleId = UUID.randomUUID();
        recoveredStore.add(List.of(new Document(staleId.toString(), "obsolete stale marker", Map.of(
                "type", "diary", "ownerId", "configured-owner"))));
        recoveredStore.add(List.of(new Document(UUID.randomUUID().toString(), "other owner stale marker", Map.of(
                "type", "diary", "ownerId", "other-owner"))));
        DiaryService recoveredProcess = service(repository, recoveredStore);
        assertEquals(1, recoveredProcess.retryPendingIndexOperations());
        DiaryService.IndexRebuildReport report = recoveredProcess.rebuildVectorIndex();

        assertTrue(report.reconciled());
        assertEquals(List.of(entry.id()), report.canonicalIds());
        DocumentRetriever retriever = io.el12stu.relamind.diary.rag.DiaryRagAdvisorFactory
                .createDiaryDocumentRetriever(recoveredStore, "configured-owner");
        assertTrue(retriever.retrieve(new Query("obsolete")).isEmpty());
        assertEquals(List.of(entry.id().toString()),
                retriever.retrieve(new Query("canonical")).stream().map(Document::getId).toList());
    }

    private DiaryRepository repository() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:diary-index-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        TestDatabase.migrate(dataSource);
        return new DiaryRepository(new JdbcTemplate(dataSource));
    }

    private DiaryService service(DiaryRepository repository, VectorStore vectorStore) {
        DiaryService service = new DiaryService(repository, "configured-owner");
        ReflectionTestUtils.setField(service, "vectorStore", vectorStore);
        return service;
    }

    private static final class FixedEmbeddingModel implements EmbeddingModel {
        private static final List<String> VOCABULARY = List.of("canonical", "obsolete", "stale", "marker");

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            return new EmbeddingResponse(request.getInstructions().stream()
                    .map(text -> new Embedding(embedText(text), 0)).toList());
        }

        @Override
        public float[] embed(Document document) {
            return embedText(document.getText());
        }

        private float[] embedText(String text) {
            List<String> tokens = List.of(text.toLowerCase(Locale.ROOT).split("[^a-z]+"));
            float[] result = new float[VOCABULARY.size()];
            for (int index = 0; index < VOCABULARY.size(); index++) {
                if (tokens.contains(VOCABULARY.get(index))) {
                    result[index] = 1.0f;
                }
            }
            return result;
        }
    }
}
