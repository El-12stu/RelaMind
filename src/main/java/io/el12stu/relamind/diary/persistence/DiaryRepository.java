package io.el12stu.relamind.diary.persistence;

import io.el12stu.relamind.diary.model.DiaryEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Relational persistence for canonical diary entries.
 *
 * <p>The schema deliberately uses VARCHAR UUIDs and ordinary TIMESTAMP columns
 * so the same DDL works with the local H2 database and PostgreSQL. Timestamps
 * are written as UTC instants.</p>
 */
@Repository
public class DiaryRepository {

    private final JdbcTemplate jdbcTemplate;

    public DiaryRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public DiaryEntry create(String ownerId, String content, String mood, List<String> tags) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                        insert into relamind_diary_entries
                            (id, owner_id, created_at, updated_at, content, mood)
                        values (?, ?, ?, ?, ?, ?)
                        """,
                id.toString(), ownerId, Timestamp.from(now), Timestamp.from(now), content, mood);
        replaceTags(ownerId, id, tags);
        return new DiaryEntry(id, now, now, content, mood, tags);
    }

    @Transactional(readOnly = true)
    public List<DiaryEntry> findAll(String ownerId) {
        List<DiaryEntry> entries = jdbcTemplate.query("""
                        select id, created_at, updated_at, content, mood
                        from relamind_diary_entries
                        where owner_id = ?
                        order by created_at desc, id desc
                        """,
                (rs, rowNum) -> new DiaryEntry(
                        UUID.fromString(rs.getString("id")),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant(),
                        rs.getString("content"),
                        rs.getString("mood"),
                        List.of()),
                ownerId);
        if (entries.isEmpty()) {
            return entries;
        }

        Map<UUID, List<String>> tagsByEntry = findTags(ownerId, entries.stream().map(DiaryEntry::id).toList());
        return entries.stream()
                .map(entry -> withTags(entry, tagsByEntry.getOrDefault(entry.id(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<DiaryEntry> findById(String ownerId, UUID id) {
        List<DiaryEntry> entries = jdbcTemplate.query("""
                        select id, created_at, updated_at, content, mood
                        from relamind_diary_entries
                        where owner_id = ? and id = ?
                        """,
                (rs, rowNum) -> new DiaryEntry(
                        UUID.fromString(rs.getString("id")),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getTimestamp("updated_at").toInstant(),
                        rs.getString("content"),
                        rs.getString("mood"),
                        List.of()),
                ownerId, id.toString());
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        DiaryEntry entry = entries.getFirst();
        return Optional.of(withTags(entry, findTags(ownerId, List.of(id)).getOrDefault(id, List.of())));
    }

    public Map<String, Long> countByMood(String ownerId, Instant from, Instant until) {
        Map<String, Long> result = new LinkedHashMap<>();
        jdbcTemplate.query("""
                select coalesce(mood, '未标注心情') as label, count(*) as total
                from relamind_diary_entries
                where owner_id = ? and created_at >= ? and created_at < ?
                group by coalesce(mood, '未标注心情') order by total desc, label
                """, (RowCallbackHandler) row -> result.put(row.getString(1), row.getLong(2)),
                ownerId, Timestamp.from(from), Timestamp.from(until));
        return result;
    }

    public List<DiaryExcerpt> recentExcerpts(String ownerId, Instant from, Instant until) {
        return jdbcTemplate.query("""
                select id, substring(content, 1, 480) as excerpt
                from relamind_diary_entries
                where owner_id = ? and created_at >= ? and created_at < ?
                order by created_at desc, id desc limit 3
                """, (row, number) -> new DiaryExcerpt(UUID.fromString(row.getString(1)), row.getString(2)),
                ownerId, Timestamp.from(from), Timestamp.from(until));
    }

    public record DiaryExcerpt(UUID diaryId, String excerpt) {}

    @Transactional
    public Optional<DiaryEntry> update(String ownerId, UUID id, String content, String mood, List<String> tags) {
        Instant updatedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        int changed = jdbcTemplate.update("""
                        update relamind_diary_entries
                        set content = ?, mood = ?, updated_at = ?
                        where owner_id = ? and id = ?
                        """,
                content, mood, Timestamp.from(updatedAt), ownerId, id.toString());
        if (changed == 0) {
            return Optional.empty();
        }
        replaceTags(ownerId, id, tags);
        return findById(ownerId, id);
    }

    @Transactional
    public boolean delete(String ownerId, UUID id) {
        return jdbcTemplate.update("""
                        delete from relamind_diary_entries
                        where owner_id = ? and id = ?
                        """,
                ownerId, id.toString()) > 0;
    }

    @Transactional
    public UUID enqueueIndexOperation(String ownerId, UUID id, String operation) {
        UUID generation = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        String product = jdbcTemplate.getDataSource() == null ? "" : databaseProductName();
        if (product.contains("PostgreSQL")) {
            jdbcTemplate.update("""
                    insert into relamind_diary_index_outbox
                        (entry_id, owner_id, operation, generation, attempts, last_error, updated_at)
                    values (?, ?, ?, ?, 0, null, ?)
                    on conflict (entry_id) do update set
                        owner_id = excluded.owner_id,
                        operation = excluded.operation,
                        generation = excluded.generation,
                        attempts = 0,
                        last_error = null,
                        updated_at = excluded.updated_at
                    """, id.toString(), ownerId, operation, generation.toString(), now);
        } else if (product.equals("H2")) {
            jdbcTemplate.update("""
                    merge into relamind_diary_index_outbox
                        (entry_id, owner_id, operation, generation, attempts, last_error, updated_at)
                    key (entry_id)
                    values (?, ?, ?, ?, 0, null, ?)
                    """, id.toString(), ownerId, operation, generation.toString(), now);
        } else {
            throw new IllegalStateException("Unsupported diary outbox database: " + product);
        }
        return generation;
    }

    @Transactional(readOnly = true)
    public List<IndexWork> pendingIndexOperations(String ownerId) {
        return jdbcTemplate.query("""
                select entry_id, operation, generation, attempts
                from relamind_diary_index_outbox
                where owner_id = ?
                order by updated_at, entry_id
                """, (rs, rowNum) -> new IndexWork(
                UUID.fromString(rs.getString("entry_id")),
                rs.getString("operation"),
                UUID.fromString(rs.getString("generation")),
                rs.getInt("attempts")), ownerId);
    }

    @Transactional
    public void markIndexSucceeded(String ownerId, IndexWork work) {
        jdbcTemplate.update("""
                delete from relamind_diary_index_outbox
                where owner_id = ? and entry_id = ? and generation = ?
                """, ownerId, work.entryId().toString(), work.generation().toString());
    }

    @Transactional
    public void markIndexFailed(String ownerId, IndexWork work, Exception exception) {
        jdbcTemplate.update("""
                update relamind_diary_index_outbox
                set attempts = attempts + 1, last_error = ?, updated_at = ?
                where owner_id = ? and entry_id = ? and generation = ?
                """,
                exception.getClass().getSimpleName(), Timestamp.from(Instant.now()),
                ownerId, work.entryId().toString(), work.generation().toString());
    }

    private String databaseProductName() {
        try (var connection = jdbcTemplate.getDataSource().getConnection()) {
            return connection.getMetaData().getDatabaseProductName();
        } catch (java.sql.SQLException exception) {
            throw new IllegalStateException("Cannot determine diary database dialect", exception);
        }
    }

    public record IndexWork(UUID entryId, String operation, UUID generation, int attempts) {}

    private Map<UUID, List<String>> findTags(String ownerId, List<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        List<Object> parameters = new ArrayList<>();
        parameters.add(ownerId);
        ids.forEach(id -> parameters.add(id.toString()));

        Map<UUID, List<String>> tagsByEntry = new LinkedHashMap<>();
        jdbcTemplate.query("""
                        select entry_id, tag
                        from relamind_diary_tags
                        where owner_id = ? and entry_id in (""" + placeholders + """
                        )
                        order by entry_id, tag_order
                        """,
                (RowCallbackHandler) rs -> {
                    tagsByEntry.computeIfAbsent(UUID.fromString(rs.getString("entry_id")), ignored -> new ArrayList<>())
                            .add(rs.getString("tag"));
                },
                parameters.toArray());
        return tagsByEntry;
    }

    private void replaceTags(String ownerId, UUID id, List<String> tags) {
        jdbcTemplate.update("delete from relamind_diary_tags where owner_id = ? and entry_id = ?",
                ownerId, id.toString());
        if (tags == null || tags.isEmpty()) {
            return;
        }
        List<Object[]> rows = new ArrayList<>(tags.size());
        for (int position = 0; position < tags.size(); position++) {
            rows.add(new Object[]{id.toString(), ownerId, position, tags.get(position)});
        }
        jdbcTemplate.batchUpdate("""
                insert into relamind_diary_tags (entry_id, owner_id, tag_order, tag)
                values (?, ?, ?, ?)
                """, rows);
    }

    private DiaryEntry withTags(DiaryEntry entry, List<String> tags) {
        return new DiaryEntry(
                entry.id(),
                entry.createdAt(),
                entry.updatedAt(),
                entry.content(),
                entry.mood(),
                tags);
    }
}
