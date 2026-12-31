package io.el12stu.relamind.diary.application;

import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.persistence.DiaryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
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
import java.nio.charset.StandardCharsets;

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
    private final TokenTextSplitter splitter = TokenTextSplitter.builder().withChunkSize(220)
            .withChunkOverlap(35).withMinChunkLengthToEmbed(1)
            .withPunctuationMarks(List.of('。', '！', '？', '；', '.', '\n')).build();
    private boolean passageIndexReady;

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
        scheduleIndex(entry.id(), "UPSERT");
    }

    private void scheduleIndexDelete(UUID id) {
        scheduleIndex(id, "DELETE");
    }

    private void scheduleIndex(UUID id, String operation) {
        diaryRepository.enqueueIndexOperation(ownerId, id, operation);
        afterCommit(this::retryPendingIndexOperations);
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

    public synchronized int retryPendingIndexOperations() {
        if (vectorStore == null) {
            return 0;
        }
        int processed = 0;
        for (DiaryRepository.IndexWork work : diaryRepository.pendingIndexOperations(ownerId)) {
            try {
                // Re-read canonical state so stale/replayed work converges to the latest SQL row.
                Optional<DiaryEntry> current = diaryRepository.findById(ownerId, work.entryId());
                var filter = new FilterExpressionBuilder();
                vectorStore.delete(filter.and(filter.eq("ownerId", ownerId),
                        filter.eq("documentId", work.entryId().toString())).build());
                if (current.isPresent()) vectorStore.add(toDocuments(current.get()));
                diaryRepository.markIndexSucceeded(ownerId, work);
                processed++;
            } catch (Exception exception) {
                diaryRepository.markIndexFailed(ownerId, work, exception);
                log.warn("Diary index operation failed for {} ({}); retained for retry",
                        work.entryId(), exception.getClass().getSimpleName());
            }
        }
        return processed;
    }

    public synchronized void ensurePassageIndex() {
        if (vectorStore != null && !passageIndexReady) rebuildVectorIndex();
    }

    public synchronized IndexRebuildReport rebuildVectorIndex() {
        if (vectorStore == null) {
            return new IndexRebuildReport(List.of(), List.of());
        }
        Filter.Expression ownerDiaryFilter = new FilterExpressionBuilder()
                .and(new FilterExpressionBuilder().eq("type", "diary"),
                        new FilterExpressionBuilder().eq("ownerId", ownerId))
                .build();
        vectorStore.delete(ownerDiaryFilter);
        List<DiaryEntry> entries = diaryRepository.findAll(ownerId);
        List<Document> documents = entries.stream().flatMap(entry -> toDocuments(entry).stream()).toList();
        if (!documents.isEmpty()) {
            vectorStore.add(documents);
        }
        List<UUID> expectedIds = entries.stream().map(DiaryEntry::id).toList();
        List<UUID> projectedIds = documents.stream()
                .map(document -> UUID.fromString((String) document.getMetadata().get("documentId"))).distinct().toList();
        if (!expectedIds.equals(projectedIds)) {
            throw new IllegalStateException("Diary index rebuild ID reconciliation failed");
        }
        passageIndexReady = true;
        return new IndexRebuildReport(expectedIds, projectedIds);
    }

    private List<Document> toDocuments(DiaryEntry entry) {
        var fragments = splitter.split(new Document(entry.content()));
        List<Document> documents = new ArrayList<>();
        for (int i = 0; i < fragments.size(); i++) {
            String id = i == 0 ? entry.id().toString() : UUID.nameUUIDFromBytes(
                    (entry.id() + ":passage:" + i).getBytes(StandardCharsets.UTF_8)).toString();
            Map<String, Object> metadata = Map.of(
                "type", "diary",
                "ownerId", ownerId,
                "documentId", entry.id().toString(),
                "createdAt", entry.createdAt().toString(),
                "createdMillis", entry.createdAt().toEpochMilli(),
                "updatedAt", entry.updatedAt().toString(),
                "chunk", i,
                "mood", entry.mood() == null ? "" : entry.mood(),
                "tags", String.join(", ", entry.tags()));
            documents.add(new Document(id, fragments.get(i).getText(), metadata));
        }
        return documents;
    }

    public record IndexRebuildReport(List<UUID> canonicalIds, List<UUID> projectedIds) {
        public IndexRebuildReport {
            canonicalIds = List.copyOf(canonicalIds);
            projectedIds = List.copyOf(projectedIds);
        }
        public boolean reconciled() {
            return canonicalIds.equals(projectedIds);
        }
    }
}
