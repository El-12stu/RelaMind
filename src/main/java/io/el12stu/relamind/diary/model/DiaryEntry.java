package io.el12stu.relamind.diary.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A diary entry returned by the diary API.
 *
 * @param id stable entry identifier
 * @param createdAt creation time in UTC
 * @param updatedAt last update time in UTC
 * @param content diary text
 * @param mood optional mood label
 * @param tags ordered, immutable tag values
 */
public record DiaryEntry(
        UUID id,
        Instant createdAt,
        Instant updatedAt,
        String content,
        String mood,
        List<String> tags
) {
    public DiaryEntry {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
