package io.el12stu.RelaMind.repository;

import io.el12stu.RelaMind.model.DiaryEntry;
import jakarta.annotation.PostConstruct;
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

    /**
     * Creates the small diary schema on first application startup. A migration
     * tool can take ownership of this DDL once the project needs versioned
     * production migrations.
     */
    @PostConstruct
    public void initializeSchema() {
        jdbcTemplate.execute("""
                create table if not exists relamind_diary_entries (
                    id varchar(36) primary key,
                    owner_id varchar(255) not null,
                    created_at timestamp not null,
                    updated_at timestamp not null,
                    content text not null,
                    mood varchar(200)
                )
                """);
        jdbcTemplate.execute("""
                create table if not exists relamind_diary_tags (
                    entry_id varchar(36) not null,
                    owner_id varchar(255) not null,
                    tag_order integer not null,
                    tag varchar(255) not null,
                    primary key (entry_id, tag_order),
                    foreign key (entry_id) references relamind_diary_entries(id) on delete cascade
                )
                """);
        jdbcTemplate.execute("""
                create index if not exists idx_relamind_diary_owner_created
                on relamind_diary_entries(owner_id, created_at)
                """);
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
