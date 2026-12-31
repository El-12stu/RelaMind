package io.el12stu.relamind.diary.application;

import io.el12stu.relamind.diary.model.DiaryEntry;

import java.util.List;
import java.util.UUID;

/**
 * Produces tentative reflections from a bounded set of canonical diary entries.
 */
public interface DiaryReflectionGenerator {

    Draft generate(String question, List<DiaryEntry> entries);

    record Draft(List<Observation> observations) {
        public Draft {
            observations = observations == null ? List.of() : List.copyOf(observations);
        }
    }

    record Observation(String text, List<UUID> evidenceIds) {
        public Observation {
            evidenceIds = evidenceIds == null ? List.of() : List.copyOf(evidenceIds);
        }
    }
}
