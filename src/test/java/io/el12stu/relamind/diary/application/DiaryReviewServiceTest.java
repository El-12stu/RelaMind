package io.el12stu.relamind.diary.application;

import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.model.DiaryReviewResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiaryReviewServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Test
    void includesMoodCountsAndOnlyKeepsInsightsWithValidEvidence() {
        DiaryService diaryService = mock(DiaryService.class);
        DiaryReflectionGenerator generator = mock(DiaryReflectionGenerator.class);
        UUID entryId = UUID.randomUUID();
        DiaryEntry entry = new DiaryEntry(
                entryId,
                Instant.now(),
                Instant.now(),
                "I felt calm after taking a walk and calling a friend.",
                "calm",
                List.of("health", "friends"));
        UUID foreignId = UUID.randomUUID();
        when(diaryService.listDiaries()).thenReturn(List.of(entry));
        when(generator.generate(anyString(), anyList())).thenReturn(
                new DiaryReflectionGenerator.Draft(List.of(
                        new DiaryReflectionGenerator.Observation(
                                "A walk and a conversation appeared in the same entry.",
                                List.of(entryId, foreignId)),
                        new DiaryReflectionGenerator.Observation(
                                "Unsupported observation.", List.of(foreignId)),
                        new DiaryReflectionGenerator.Observation(" ", List.of(entryId)))));

        DiaryReviewResponse response = new DiaryReviewService(diaryService, generator, ZONE.toString())
                .review(30, null);

        assertEquals(1, response.totalEntries());
        assertEquals(1, response.analyzedEntries());
        assertEquals(1, response.moodCounts().get("calm"));
        assertEquals(1, response.insights().size());
        assertEquals(List.of(entryId), response.insights().getFirst().evidenceIds());
        assertEquals(entryId, response.evidence().getFirst().id());
        assertEquals("available", response.analysisStatus());
    }

    @Test
    void returnsDeterministicEmptyReviewWithoutCallingModel() {
        DiaryService diaryService = mock(DiaryService.class);
        DiaryReflectionGenerator generator = mock(DiaryReflectionGenerator.class);
        when(diaryService.listDiaries()).thenReturn(List.of());

        DiaryReviewResponse response = new DiaryReviewService(diaryService, generator, ZONE.toString())
                .review(7, null);

        assertEquals(0, response.totalEntries());
        assertEquals(0, response.analyzedEntries());
        assertEquals("no_entries", response.analysisStatus());
        verify(generator, never()).generate(anyString(), anyList());
    }

    @Test
    void boundsReviewWindowAndQuestionLength() {
        DiaryReviewService service = new DiaryReviewService(
                mock(DiaryService.class), mock(DiaryReflectionGenerator.class), ZONE.toString());

        assertThrows(IllegalArgumentException.class, () -> service.review(0, null));
        assertThrows(IllegalArgumentException.class, () -> service.review(91, null));
        assertThrows(IllegalArgumentException.class, () -> service.review(30, "x".repeat(501)));
    }
}
