package io.el12stu.RelaMind.repository;

import io.el12stu.RelaMind.model.DiaryEntry;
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
        repository = new DiaryRepository(new JdbcTemplate(dataSource));
        repository.initializeSchema();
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
}
