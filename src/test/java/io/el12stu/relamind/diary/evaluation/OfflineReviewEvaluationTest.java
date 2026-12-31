package io.el12stu.relamind.diary.evaluation;

import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.model.DiaryReviewResponse;
import io.el12stu.relamind.diary.rag.DiaryRagAdvisorFactory;
import io.el12stu.relamind.diary.application.DiaryReflectionGenerator;
import io.el12stu.relamind.diary.application.DiaryReviewService;
import io.el12stu.relamind.diary.application.DiaryService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.vectorstore.SimpleVectorStore;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class OfflineReviewEvaluationTest {

    private record Case(String name, String query, List<UUID> relevantIds, boolean abstain) {}

    @Test
    void productionRetrieverMeetsOfflineAcceptanceThresholds() {
        UUID walk = UUID.randomUUID();
        UUID sleepOne = UUID.randomUUID();
        UUID sleepTwo = UUID.randomUUID();
        UUID energyLow = UUID.randomUUID();
        UUID energyRecovered = UUID.randomUUID();
        List<Case> cases = List.of(
                new Case("answerable", "walk", List.of(walk), false),
                new Case("multi-evidence", "sleep", List.of(sleepOne, sleepTwo), false),
                new Case("no-evidence", "concert", List.of(), true),
                new Case("contradictory-temporal", "energy", List.of(energyLow, energyRecovered), false));

        List<Document> corpus = List.of(
                diary(walk, "walk with a friend", "owner-a"),
                diary(sleepOne, "sleep improved after rest", "owner-a"),
                diary(sleepTwo, "sleep and quiet evening", "owner-a"),
                diary(energyLow, "energy was low monday", "owner-a"),
                diary(energyRecovered, "energy recovered tuesday", "owner-a"),
                diary(UUID.randomUUID(), "walk notes for another owner", "owner-b"),
                new Document(UUID.randomUUID().toString(), "walk advice article", Map.of("type", "article", "ownerId", "owner-a")));
        var vectorStore = SimpleVectorStore.builder(new DeterministicEmbeddingModel()).build();
        vectorStore.add(corpus);
        var retriever = DiaryRagAdvisorFactory.createDiaryDocumentRetriever(vectorStore, "owner-a");

        int supported = 0;
        int recallHits = 0;
        int citationCovered = 0;
        int validCitationCount = 0;
        int totalCitationCount = 0;
        int unsupportedAnswers = 0;
        List<String> retrievedReport = new ArrayList<>();
        for (Case sample : cases) {
            List<Document> retrieved = retriever.retrieve(new org.springframework.ai.rag.Query(sample.query()));
            List<String> retrievedIds = retrieved.stream().map(Document::getId).toList();
            List<String> providerCitations = fakeProviderCitations(retrieved);
            retrievedReport.add(sample.name() + "=" + retrievedIds + " citations=" + providerCitations);
            if (sample.relevantIds().isEmpty()) {
                if (!providerCitations.isEmpty()) {
                    unsupportedAnswers++;
                }
                continue;
            }
            supported++;
            if (retrievedIds.containsAll(sample.relevantIds().stream().map(UUID::toString).toList())) {
                recallHits++;
            }
            if (!providerCitations.isEmpty()) {
                citationCovered++;
            }
            totalCitationCount += providerCitations.size();
            validCitationCount += (int) providerCitations.stream().filter(id -> corpus.stream()
                    .anyMatch(document -> document.getId().equals(id)
                            && "diary".equals(document.getMetadata().get("type"))
                            && "owner-a".equals(document.getMetadata().get("ownerId")))).count();
        }
        double recallAt5 = (double) recallHits / supported;
        double citationCoverage = (double) citationCovered / supported;
        double citationValidity = (double) validCitationCount / Math.max(1, totalCitationCount);

        assertTrue(recallAt5 >= 0.85, "Recall@5=" + recallAt5 + ", samples=" + retrievedReport);
        assertEquals(1.0, citationCoverage, 0.0, "citation coverage; samples=" + retrievedReport);
        assertEquals(1.0, citationValidity, 0.0, "citation validity; samples=" + retrievedReport);
        assertEquals(0, unsupportedAnswers, "unsupported answers; samples=" + retrievedReport);
    }

    @Test
    void reviewWindowAndSanitizerRejectOutOfWindowAndUnknownCitationIds() {
        DiaryService diaryService = mock(DiaryService.class);
        DiaryReflectionGenerator generator = mock(DiaryReflectionGenerator.class);
        UUID known = UUID.randomUUID();
        UUID unknown = UUID.randomUUID();
        DiaryEntry inWindow = new DiaryEntry(known, Instant.now(), Instant.now(), "walk then slept", null, List.of());
        DiaryEntry outOfWindow = new DiaryEntry(unknown, Instant.parse("2001-01-01T00:00:00Z"),
                Instant.parse("2001-01-01T00:00:00Z"), "winter concert", null, List.of());
        when(diaryService.listDiaries()).thenReturn(List.of(inWindow, outOfWindow));
        when(generator.generate(anyString(), anyList())).thenReturn(new DiaryReflectionGenerator.Draft(List.of(
                new DiaryReflectionGenerator.Observation("supported", List.of(known, unknown)),
                new DiaryReflectionGenerator.Observation("unknown only", List.of(unknown)))));

        DiaryReviewResponse response = new DiaryReviewService(diaryService, generator, "UTC").review(30, null);

        assertEquals(1, response.totalEntries());
        assertEquals(1, response.evidence().size());
        assertEquals(1, response.insights().size());
        assertEquals(List.of(known), response.insights().getFirst().evidenceIds());
        verify(generator).generate(anyString(), anyList());
    }

    private static Document diary(UUID id, String content, String ownerId) {
        return new Document(id.toString(), content, Map.of("type", "diary", "ownerId", ownerId));
    }

    private static List<String> fakeProviderCitations(List<Document> retrieved) {
        return retrieved.stream().map(Document::getId).distinct().toList();
    }

    private static final class DeterministicEmbeddingModel implements EmbeddingModel {
        private static final List<String> VOCABULARY = List.of(
                "walk", "friend", "sleep", "rest", "quiet", "evening",
                "energy", "low", "monday", "recovered", "tuesday", "concert");

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            List<Embedding> embeddings = request.getInstructions().stream()
                    .map(text -> new Embedding(embedTokens(text), 0))
                    .toList();
            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return embedTokens(document.getText());
        }

        private float[] embedTokens(String text) {
            String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
            float[] vector = new float[VOCABULARY.size()];
            for (int i = 0; i < VOCABULARY.size(); i++) {
                if (List.of(normalized.split("[^a-z]+")).contains(VOCABULARY.get(i))) {
                    vector[i] = 1.0f;
                }
            }
            return vector;
        }
    }
}
