package io.el12stu.relamind.diary.model;

import java.util.List;
import java.util.UUID;

/**
 * A reflection statement with explicit links to the diary entries that support it.
 */
public record DiaryReviewInsight(String observation, List<UUID> evidenceIds) {
    public DiaryReviewInsight {
        evidenceIds = evidenceIds == null ? List.of() : List.copyOf(evidenceIds);
    }
}
