package io.el12stu.relamind.diary.api;

import io.el12stu.relamind.TestDatabase;
import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.persistence.DiaryRepository;
import io.el12stu.relamind.diary.application.DiaryService;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DiaryControllerTest {

    private DiaryController controller;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:diary-controller-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        TestDatabase.migrate(dataSource);
        DiaryRepository repository = new DiaryRepository(new JdbcTemplate(dataSource));
        controller = new DiaryController(new DiaryService(repository, "test-owner"));
    }

    @Test
    void preservesSaveResponseShapeAndReturnsCanonicalId() {
        DiaryController.SaveDiaryRequest request = new DiaryController.SaveDiaryRequest();
        request.setContent("a journal entry");
        request.setMood("steady");
        request.setTags(List.of("work", "health"));

        var response = controller.saveDiary(request);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals("日记保存成功，已保存到日记库中", response.getBody().getMessage());
        assertNotNull(response.getBody().getDocumentId());
        UUID id = UUID.fromString(response.getBody().getDocumentId());
        DiaryEntry entry = controller.getDiary(id).getBody();
        assertEquals("a journal entry", entry.content());
        assertEquals("steady", entry.mood());
        assertEquals(List.of("work", "health"), entry.tags());
    }

    @Test
    void rejectsCallerSuppliedIdentityAndBlankContent() {
        DiaryController.SaveDiaryRequest withCallerId = new DiaryController.SaveDiaryRequest();
        withCallerId.setUserId("someone-else");
        withCallerId.setContent("private journal entry");
        assertEquals(400, controller.saveDiary(withCallerId).getStatusCode().value());
        assertTrue(controller.listDiaries().isEmpty());

        DiaryController.SaveDiaryRequest blank = new DiaryController.SaveDiaryRequest();
        blank.setContent("   ");
        assertEquals(400, controller.saveDiary(blank).getStatusCode().value());
        assertTrue(controller.listDiaries().isEmpty());
    }

    @Test
    void quickSaveCreatesAnEntryAndReturnsItsId() {
        var response = controller.quickSaveDiary("A quick note");

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        assertEquals(1, controller.listDiaries().size());
        assertNotNull(response.getBody().getDocumentId());
    }

    @Test
    void exposesCompleteCrudWorkflow() {
        DiaryController.SaveDiaryRequest create = new DiaryController.SaveDiaryRequest();
        create.setContent("Original");
        create.setTags(List.of("first"));
        UUID id = UUID.fromString(controller.saveDiary(create).getBody().getDocumentId());

        assertEquals(1, controller.listDiaries().size());
        assertEquals(200, controller.getDiary(id).getStatusCode().value());
        assertEquals(404, controller.getDiary(UUID.randomUUID()).getStatusCode().value());

        DiaryController.SaveDiaryRequest update = new DiaryController.SaveDiaryRequest();
        update.setContent("Revised");
        update.setMood("clear");
        update.setTags(List.of("second", "reflection"));
        var updatedResponse = controller.updateDiary(id, update);
        assertEquals(200, updatedResponse.getStatusCode().value());
        DiaryEntry updated = (DiaryEntry) updatedResponse.getBody();
        assertEquals("Revised", updated.content());
        assertEquals("clear", updated.mood());
        assertEquals(List.of("second", "reflection"), updated.tags());

        assertEquals(204, controller.deleteDiary(id).getStatusCode().value());
        assertEquals(404, controller.getDiary(id).getStatusCode().value());
        assertEquals(404, controller.deleteDiary(id).getStatusCode().value());
    }

    @Test
    void updateRejectsCallerSuppliedIdentity() {
        DiaryController.SaveDiaryRequest create = new DiaryController.SaveDiaryRequest();
        create.setContent("Original");
        UUID id = UUID.fromString(controller.saveDiary(create).getBody().getDocumentId());

        DiaryController.SaveDiaryRequest update = new DiaryController.SaveDiaryRequest();
        update.setUserId("other-owner");
        update.setContent("Attempted update");

        assertEquals(400, controller.updateDiary(id, update).getStatusCode().value());
        assertEquals("Original", controller.getDiary(id).getBody().content());
    }
}
