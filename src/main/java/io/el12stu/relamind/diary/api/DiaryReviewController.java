package io.el12stu.relamind.diary.api;

import io.el12stu.relamind.diary.model.DiaryReviewResponse;
import io.el12stu.relamind.diary.application.DiaryReviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/diary")
public class DiaryReviewController {

    public record ReviewRequest(Integer days, String question) {}

    private final DiaryReviewService diaryReviewService;

    public DiaryReviewController(DiaryReviewService diaryReviewService) {
        this.diaryReviewService = diaryReviewService;
    }

    @PostMapping("/review")
    public ResponseEntity<?> review(
            @RequestBody(required = false) ReviewRequest request) {
        try {
            int days = request == null || request.days() == null ? 30 : request.days();
            String question = request == null ? null : request.question();
            DiaryReviewResponse response = diaryReviewService.review(days, question);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }
}
