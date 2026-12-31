package io.el12stu.relamind.agent.task;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class PersonalTask {
    private PersonalTask() {}

    public enum Kind { PERSONAL_REVIEW, MEMORY_VIDEO }

    public enum Status {
        QUEUED, RUNNING, AWAITING_APPROVAL, SUCCEEDED, FAILED, CANCELLED, OUTCOME_UNKNOWN;

        public boolean finished() {
            return switch (this) {
                case SUCCEEDED, FAILED, CANCELLED, OUTCOME_UNKNOWN -> true;
                default -> false;
            };
        }
    }

    public record Input(
            Kind kind, String question, LocalDate from, LocalDate to, List<UUID> diaryIds,
            List<Source> sources, String style, boolean externalProcessingConfirmed, UUID previousTaskId,
            Source activityCsv) {}

    public record Source(String name, String text) {}

    public record Evidence(String id, UUID diaryId, LocalDate date, String label, String excerpt) {}

    public record Review(String answer, List<Evidence> evidence, ActivityTimeline activityTimeline) {}

    public record ActivityRecord(int number, String activity, int durationMinutes) {}

    public record ActivityDay(LocalDate date, int durationMinutes, UUID diaryId, List<ActivityRecord> records) {}

    public record ActivityTimeline(String sourceName, LocalDate from, LocalDate to, List<ActivityDay> days) {}

    public record Draft(UUID version, String title, List<String> scenes, String visualPrompt) {}

    public record Preview(UUID version, String title, List<String> scenes) {
        static Preview from(Draft draft) {
            return draft == null ? null : new Preview(draft.version, draft.title, draft.scenes);
        }
    }

    public record View(UUID id, Kind kind, Status status, Preview preview, Review review) {}

    public record Event(long sequence, String type, String message) {}

    record Work(UUID id, String ownerId, UUID lease, Input input, Draft draft, boolean approved) {}
}
