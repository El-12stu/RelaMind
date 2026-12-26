package io.el12stu.RelaMind.service;

import io.el12stu.RelaMind.model.DiaryEntry;
import io.el12stu.RelaMind.repository.DiaryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns diary CRUD and the optional, derived vector index.
 * The relational entry is canonical; vector indexing is best effort and is
 * intentionally performed after the database transaction commits.
 */
@Service
@Slf4j
public class DiaryService {

    private final DiaryRepository diaryRepository;
    private final String ownerId;

    @Autowired(required = false)
    private VectorStore vectorStore;

    public DiaryService(
            DiaryRepository diaryRepository,
            @Value("${relamind.session.owner-id:local-owner}") String ownerId) {
        if (!StringUtils.hasText(ownerId)) {
            throw new IllegalArgumentException("relamind.session.owner-id must not be blank");
        }
        this.diaryRepository = diaryRepository;
        this.ownerId = ownerId;
    }

    @Transactional
    public DiaryEntry createDiary(String content, String mood, List<String> tags) {
        String normalizedContent = normalizeRequiredContent(content);
        DiaryEntry entry = diaryRepository.create(
                ownerId,
                normalizedContent,
                normalizeOptionalText(mood),
                normalizeTags(tags));
        scheduleIndexUpsert(entry);
        return entry;
    }

    @Transactional(readOnly = true)
    public List<DiaryEntry> listDiaries() {
        return diaryRepository.findAll(ownerId);
    }

    @Transactional(readOnly = true)
    public Optional<DiaryEntry> getDiary(UUID id) {
        return diaryRepository.findById(ownerId, id);
    }

    @Transactional
    public Optional<DiaryEntry> updateDiary(UUID id, String content, String mood, List<String> tags) {
        Optional<DiaryEntry> updated = diaryRepository.update(
                ownerId,
                id,
                normalizeRequiredContent(content),
                normalizeOptionalText(mood),
                normalizeTags(tags));
        updated.ifPresent(this::scheduleIndexUpsert);
        return updated;
    }

    @Transactional
    public boolean deleteDiary(UUID id) {
        boolean deleted = diaryRepository.delete(ownerId, id);
        if (deleted) {
            scheduleIndexDelete(id);
        }
        return deleted;
    }

    /**
     * Backward-compatible service method for callers that only need a success
     * flag. The controller's save endpoints use {@link #createDiary} so they
     * can return the created entry ID.
     */
    public boolean saveDiary(String ignoredCallerUserId, String content, String mood, List<String> tags) {
        createDiary(content, mood, tags);
        return true;
    }

    public boolean saveDiary(String content) {
        return saveDiary(null, content, null, null);
    }

    public boolean saveDiary(String ignoredCallerUserId, String content) {
        return saveDiary(ignoredCallerUserId, content, null, null);
    }

    private String normalizeRequiredContent(String content) {
        if (!StringUtils.hasText(content)) {
            throw new IllegalArgumentException("日记内容不能为空");
        }
        return content.trim();
    }

    private String normalizeOptionalText(String text) {
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    private List<String> normalizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String tag : tags) {
            if (StringUtils.hasText(tag)) {
                normalized.add(tag.trim());
            }
        }
        return List.copyOf(new ArrayList<>(normalized));
    }

    private void scheduleIndexUpsert(DiaryEntry entry) {
        afterCommit(() -> indexUpsert(entry));
    }

    private void scheduleIndexDelete(UUID id) {
        afterCommit(() -> indexDelete(id));
    }

    private void afterCommit(Runnable operation) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            operation.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                operation.run();
            }
        });
    }

    private void indexUpsert(DiaryEntry entry) {
        if (vectorStore == null) {
            return;
        }
        try {
            vectorStore.delete(List.of(entry.id().toString()));
            StringBuilder text = new StringBuilder();
            text.append("Date: ").append(entry.createdAt()).append('\n');
            if (entry.mood() != null) {
                text.append("Mood: ").append(entry.mood()).append('\n');
            }
            if (!entry.tags().isEmpty()) {
                text.append("Tags: ").append(String.join(", ", entry.tags())).append('\n');
            }
            text.append("Content: ").append(entry.content());
            Map<String, Object> metadata = Map.of(
                    "type", "diary",
                    "ownerId", ownerId,
                    "documentId", entry.id().toString(),
                    "createdAt", entry.createdAt().toString(),
                    "updatedAt", entry.updatedAt().toString());
            vectorStore.add(List.of(new Document(entry.id().toString(), text.toString(), metadata)));
        } catch (Exception exception) {
            log.warn("Diary {} committed to SQL but vector index refresh failed ({}); SQL remains canonical",
                    entry.id(), exception.getClass().getSimpleName());
        }
    }

    private void indexDelete(UUID id) {
        if (vectorStore == null) {
            return;
        }
        try {
            vectorStore.delete(List.of(id.toString()));
        } catch (Exception exception) {
            log.warn("Diary {} committed to SQL but vector index delete failed ({}); stale derived data may remain",
                    id, exception.getClass().getSimpleName());
        }
    }
}
