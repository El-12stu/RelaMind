package io.el12stu.relamind.diary.model;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A compact, user-verifiable source excerpt included in a review response.
 */
public record DiaryReviewEvidence(
        UUID id,
        LocalDate date,
        String mood,
        List<String> tags,
        String excerpt
) {
    public DiaryReviewEvidence {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
