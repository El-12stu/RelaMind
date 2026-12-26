package io.el12stu.RelaMind.service;

import io.el12stu.RelaMind.model.DiaryEntry;
import io.el12stu.RelaMind.repository.DiaryRepository;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class DiaryServiceIndexSyncTest {

    @Test
    void writesOwnerMetadataSoRagCanApplyTheSameOwnerFilter() {
        DiaryRepository repository = repository();
        VectorStore vectorStore = mock(VectorStore.class);
        DiaryService service = service(repository, vectorStore);

        DiaryEntry entry = service.createDiary("A private note", "calm", List.of("reflection"));

        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<List<Document>> documents =
                org.mockito.ArgumentCaptor.forClass((Class<List<Document>>) (Class<?>) List.class);
        verify(vectorStore).add(documents.capture());
        Document indexed = documents.getValue().getFirst();
        assertEquals("diary", indexed.getMetadata().get("type"));
        assertEquals("configured-owner", indexed.getMetadata().get("ownerId"));
        assertEquals(entry.id().toString(), indexed.getId());
    }

    @Test
    void keepsSqlEntryWhenDerivedVectorIndexWriteFails() {
        DiaryRepository repository = repository();
        VectorStore vectorStore = mock(VectorStore.class);
        doThrow(new IllegalStateException("offline")).when(vectorStore).add(anyList());
        DiaryService service = service(repository, vectorStore);

        DiaryEntry entry = service.createDiary("Still saved canonically", null, List.of());

        assertEquals("Still saved canonically",
                repository.findById("configured-owner", entry.id()).orElseThrow().content());
    }

    private DiaryRepository repository() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:diary-index-" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        DiaryRepository repository = new DiaryRepository(new JdbcTemplate(dataSource));
        repository.initializeSchema();
        return repository;
    }

    private DiaryService service(DiaryRepository repository, VectorStore vectorStore) {
        DiaryService service = new DiaryService(repository, "configured-owner");
        ReflectionTestUtils.setField(service, "vectorStore", vectorStore);
        return service;
    }
}
