package io.el12stu.RelaMind.controller;

import io.el12stu.RelaMind.service.DiaryService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DiaryControllerTest {

    private final DiaryService diaryService = mock(DiaryService.class);
    private final DiaryController controller = new DiaryController(diaryService);

    @Test
    void rejectsCallerSuppliedUserIdWithoutSaving() {
        DiaryController.SaveDiaryRequest request = new DiaryController.SaveDiaryRequest();
        request.setUserId("someone-else");
        request.setContent("private journal entry");

        var response = controller.saveDiary(request);

        assertEquals(400, response.getStatusCode().value());
        assertFalse(response.getBody().isSuccess());
        verifyNoInteractions(diaryService);
    }

    @Test
    void savesDiaryWithoutTrustingCallerIdentity() {
        DiaryController.SaveDiaryRequest request = new DiaryController.SaveDiaryRequest();
        request.setContent("a journal entry");
        when(diaryService.saveDiary(isNull(), eq("a journal entry"), isNull(), isNull())).thenReturn(true);

        var response = controller.saveDiary(request);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().isSuccess());
        verify(diaryService).saveDiary(isNull(), eq("a journal entry"), isNull(), isNull());
    }

    @Test
    void rejectsBlankDiaryContent() {
        DiaryController.SaveDiaryRequest request = new DiaryController.SaveDiaryRequest();
        request.setContent("   ");

        var response = controller.saveDiary(request);

        assertEquals(400, response.getStatusCode().value());
        assertFalse(response.getBody().isSuccess());
        verifyNoInteractions(diaryService);
    }
}
