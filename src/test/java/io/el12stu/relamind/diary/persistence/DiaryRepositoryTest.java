package io.el12stu.relamind.diary.persistence;

import io.el12stu.relamind.TestDatabase;
import io.el12stu.relamind.diary.model.DiaryEntry;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DiaryRepositoryTest {

    private DiaryRepository repository;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:diary-repository-" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        TestDatabase.migrate(dataSource);
        repository = new DiaryRepository(new JdbcTemplate(dataSource));
    }

    @Test
    void persistsEntriesAndTagsAndScopesEveryOperationToOwner() {
        DiaryEntry created = repository.create("owner-a", "First entry", "calm", List.of("work", "family"));

        DiaryEntry found = repository.findById("owner-a", created.id()).orElseThrow();
        assertEquals(created.id(), found.id());
        assertEquals("First entry", found.content());
        assertEquals("calm", found.mood());
        assertEquals(List.of("work", "family"), found.tags());
        assertTrue(found.updatedAt().compareTo(found.createdAt()) >= 0);

        assertTrue(repository.findAll("owner-a").contains(found));
        assertTrue(repository.findAll("owner-b").isEmpty());
        assertTrue(repository.findById("owner-b", created.id()).isEmpty());
        assertFalse(repository.delete("owner-b", created.id()));
    }

    @Test
    void updatesContentMoodAndTagsThenDeletesTheEntry() {
        DiaryEntry created = repository.create("owner-a", "Before", "tense", List.of("old"));

        DiaryEntry updated = repository.update("owner-a", created.id(), "After", "hopeful", List.of("new", "focus"))
                .orElseThrow();
        assertEquals(created.id(), updated.id());
        assertEquals(created.createdAt(), updated.createdAt());
        assertEquals("After", updated.content());
        assertEquals("hopeful", updated.mood());
        assertEquals(List.of("new", "focus"), updated.tags());
        assertFalse(repository.update("owner-b", created.id(), "Wrong owner", null, List.of()).isPresent());

        assertTrue(repository.delete("owner-a", created.id()));
        assertTrue(repository.findById("owner-a", created.id()).isEmpty());
        assertTrue(repository.findAll("owner-a").isEmpty());
    }

    @Test
    void listsNewestEntriesFirst() throws InterruptedException {
        DiaryEntry older = repository.create("owner-a", "Older", null, List.of());
        Thread.sleep(3);
        DiaryEntry newer = repository.create("owner-a", "Newer", null, List.of());

        List<DiaryEntry> entries = repository.findAll("owner-a");
        assertEquals(2, entries.size());
        assertEquals(newer.id(), entries.getFirst().id());
        assertEquals(older.id(), entries.getLast().id());
    }

    @Test
    void versionsAnExistingUnmanagedDiarySchemaWithoutDroppingCanonicalRows() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:diary-legacy-" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                create table relamind_diary_entries (
                    id varchar(36) primary key,
                    owner_id varchar(255) not null,
                    created_at timestamp not null,
                    updated_at timestamp not null,
                    content text not null,
                    mood varchar(200)
                )
                """);
        String existingId = java.util.UUID.randomUUID().toString();
        jdbc.update("""
                insert into relamind_diary_entries
                    (id, owner_id, created_at, updated_at, content, mood)
                values (?, ?, current_timestamp, current_timestamp, ?, null)
                """, existingId, "owner-a", "legacy row");

        TestDatabase.migrate(dataSource);
        DiaryRepository migrated = new DiaryRepository(jdbc);
        assertEquals("legacy row", migrated.findById("owner-a", java.util.UUID.fromString(existingId))
                .orElseThrow().content());
        migrated.enqueueIndexOperation("owner-a", java.util.UUID.fromString(existingId), "UPSERT");
        assertEquals(1, migrated.pendingIndexOperations("owner-a").size());
    }
}
