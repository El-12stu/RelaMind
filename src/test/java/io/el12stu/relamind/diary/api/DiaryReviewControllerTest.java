package io.el12stu.relamind.diary.api;

import io.el12stu.relamind.diary.model.DiaryReviewResponse;
import io.el12stu.relamind.diary.application.DiaryReviewService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiaryReviewControllerTest {

    @Test
    void defaultsMissingRequestToThirtyDays() {
        DiaryReviewService service = mock(DiaryReviewService.class);
        DiaryReviewResponse expected = new DiaryReviewResponse(
                LocalDate.now(), LocalDate.now(), 0, 0, Map.of(), List.of(), List.of(), "no_entries");
        when(service.review(30, null)).thenReturn(expected);

        var response = new DiaryReviewController(service).review(null);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(expected, response.getBody());
        verify(service).review(30, null);
    }

    @Test
    void reportsInvalidWindowAsBadRequest() {
        DiaryReviewService service = mock(DiaryReviewService.class);
        when(service.review(91, null)).thenThrow(new IllegalArgumentException("invalid window"));

        var response = new DiaryReviewController(service)
                .review(new DiaryReviewController.ReviewRequest(91, null));

        assertEquals(400, response.getStatusCode().value());
    }
}
