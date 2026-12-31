package io.el12stu.relamind.diary.persistence;

import io.el12stu.relamind.TestDatabase;
import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.application.DiaryService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@Tag("external")
@Testcontainers(disabledWithoutDocker = true)
class DiaryRepositoryPostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void postgresMigrationOutboxRetryReplayAndDeleteOrdering() {
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        TestDatabase.migrate(dataSource);
        DiaryRepository repository = new DiaryRepository(new JdbcTemplate(dataSource));

        DiaryEntry entry = repository.create("owner", "canonical", null, List.of());
        var first = repository.enqueueIndexOperation("owner", entry.id(), "UPSERT");
        var newer = repository.enqueueIndexOperation("owner", entry.id(), "UPSERT");
        repository.markIndexSucceeded("owner",
                new DiaryRepository.IndexWork(entry.id(), "UPSERT", first, 0));
        assertEquals(newer, repository.pendingIndexOperations("owner").getFirst().generation());

        VectorStore vectorStore = mock(VectorStore.class);
        DiaryService restarted = new DiaryService(repository, "owner");
        ReflectionTestUtils.setField(restarted, "vectorStore", vectorStore);
        assertEquals(1, restarted.retryPendingIndexOperations());
        assertTrue(repository.pendingIndexOperations("owner").isEmpty());
        verify(vectorStore).add(anyList());

        restarted.updateDiary(entry.id(), "updated", null, List.of());
        assertTrue(repository.pendingIndexOperations("owner").isEmpty());
        assertTrue(restarted.deleteDiary(entry.id()));
        assertTrue(repository.pendingIndexOperations("owner").isEmpty());
        verify(vectorStore, times(3)).delete(any(org.springframework.ai.vectorstore.filter.Filter.Expression.class));
        verify(vectorStore, times(2)).add(anyList());
        assertTrue(repository.findById("owner", entry.id()).isEmpty());
    }
}
