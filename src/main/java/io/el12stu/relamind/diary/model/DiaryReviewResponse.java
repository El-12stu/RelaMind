package io.el12stu.relamind.diary.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * A time-bounded review whose counts are computed from diary records and whose
 * AI observations link back to those records.
 */
public record DiaryReviewResponse(
        LocalDate from,
        LocalDate through,
        int totalEntries,
        int analyzedEntries,
        Map<String, Integer> moodCounts,
        List<DiaryReviewInsight> insights,
        List<DiaryReviewEvidence> evidence,
        String analysisStatus
) {
    public DiaryReviewResponse {
        moodCounts = moodCounts == null ? Map.of() : Map.copyOf(moodCounts);
        insights = insights == null ? List.of() : List.copyOf(insights);
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
    }
}
