package io.el12stu.relamind.diary.application;

import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.model.DiaryReviewEvidence;
import io.el12stu.relamind.diary.model.DiaryReviewInsight;
import io.el12stu.relamind.diary.model.DiaryReviewResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Builds bounded, source-backed reflections from the relational diary source.
 */
@Service
@Slf4j
public class DiaryReviewService {

    static final int MAX_REVIEW_DAYS = 90;
    static final int MAX_ANALYZED_ENTRIES = 20;
    static final int MAX_EXCERPT_LENGTH = 320;

    private final DiaryService diaryService;
    private final DiaryReflectionGenerator reflectionGenerator;
    private final ZoneId zoneId;

    public DiaryReviewService(
            DiaryService diaryService,
            DiaryReflectionGenerator reflectionGenerator,
            @Value("${relamind.diary.zone-id:Asia/Shanghai}") String zoneId) {
        this.diaryService = diaryService;
        this.reflectionGenerator = reflectionGenerator;
        this.zoneId = ZoneId.of(zoneId);
    }

    public DiaryReviewResponse review(int days, String question) {
        if (days < 1 || days > MAX_REVIEW_DAYS) {
            throw new IllegalArgumentException("回顾范围必须在 1 到 90 天之间");
        }
        if (question != null && question.length() > 500) {
            throw new IllegalArgumentException("回顾问题不能超过 500 个字符");
        }

        LocalDate through = LocalDate.now(zoneId);
        LocalDate from = through.minusDays(days - 1L);
        List<DiaryEntry> entries = diaryService.listDiaries().stream()
                .filter(entry -> {
                    LocalDate date = entry.createdAt().atZone(zoneId).toLocalDate();
                    return !date.isBefore(from) && !date.isAfter(through);
                })
                .sorted(Comparator.comparing(DiaryEntry::createdAt).reversed())
                .toList();

        Map<String, Integer> moodCounts = countMoods(entries);
        if (entries.isEmpty()) {
            return new DiaryReviewResponse(
                    from, through, 0, 0, moodCounts, List.of(), List.of(), "no_entries");
        }

        List<DiaryEntry> analyzed = entries.stream().limit(MAX_ANALYZED_ENTRIES).toList();
        List<DiaryReviewEvidence> evidence = analyzed.stream().map(this::toEvidence).toList();
        Map<UUID, DiaryReviewEvidence> evidenceById = new LinkedHashMap<>();
        evidence.forEach(item -> evidenceById.put(item.id(), item));

        List<DiaryReviewInsight> insights = List.of();
        String status = "available";
        try {
            DiaryReflectionGenerator.Draft draft = reflectionGenerator.generate(
                    StringUtils.hasText(question) ? question.trim() : "请回顾这段时间的经历与变化",
                    analyzed);
            insights = sanitizeInsights(draft, evidenceById);
        } catch (RuntimeException exception) {
            log.warn("Diary review reflection generation failed; returning deterministic counts and evidence",
                    exception.getClass().getSimpleName());
            status = "reflection_unavailable";
        }

        return new DiaryReviewResponse(
                from,
                through,
                entries.size(),
                analyzed.size(),
                moodCounts,
                insights,
                evidence,
                status);
    }

    List<DiaryReviewInsight> sanitizeInsights(
            DiaryReflectionGenerator.Draft draft,
            Map<UUID, DiaryReviewEvidence> evidenceById) {
        if (draft == null || draft.observations() == null) {
            return List.of();
        }
        List<DiaryReviewInsight> result = new ArrayList<>();
        for (DiaryReflectionGenerator.Observation observation : draft.observations()) {
            if (observation == null || !StringUtils.hasText(observation.text())) {
                continue;
            }
            LinkedHashSet<UUID> validIds = new LinkedHashSet<>();
            for (UUID id : observation.evidenceIds()) {
                if (evidenceById.containsKey(id)) {
                    validIds.add(id);
                }
            }
            if (!validIds.isEmpty()) {
                result.add(new DiaryReviewInsight(observation.text().trim(), List.copyOf(validIds)));
            }
        }
        return List.copyOf(result);
    }

    private Map<String, Integer> countMoods(List<DiaryEntry> entries) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (DiaryEntry entry : entries) {
            if (StringUtils.hasText(entry.mood())) {
                result.merge(entry.mood(), 1, Integer::sum);
            }
        }
        return result;
    }

    private DiaryReviewEvidence toEvidence(DiaryEntry entry) {
        String content = entry.content().trim();
        String excerpt = content.length() <= MAX_EXCERPT_LENGTH
                ? content
                : content.substring(0, MAX_EXCERPT_LENGTH).trim() + "…";
        Instant createdAt = entry.createdAt();
        return new DiaryReviewEvidence(
                entry.id(),
                createdAt.atZone(zoneId).toLocalDate(),
                entry.mood(),
                entry.tags(),
                excerpt);
    }
}
