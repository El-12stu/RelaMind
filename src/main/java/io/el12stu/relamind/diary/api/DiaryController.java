package io.el12stu.relamind.diary.api;

import io.el12stu.relamind.diary.model.DiaryEntry;
import io.el12stu.relamind.diary.application.DiaryService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST API for the single configured diary owner.
 */
@RestController
@RequestMapping("/diary")
@Slf4j
public class DiaryController {

    private final DiaryService diaryService;

    public DiaryController(DiaryService diaryService) {
        this.diaryService = diaryService;
    }

    /**
     * Write request shared by the original save routes and the update route.
     * userId is retained for request compatibility, but clients cannot choose
     * the server-configured diary owner.
     */
    @Data
    public static class SaveDiaryRequest {
        private String userId;
        private String content;
        private String mood;
        private List<String> tags;
    }

    /**
     * Existing save response shape. documentId is now populated with the
     * canonical relational entry UUID.
     */
    @Data
    public static class SaveDiaryResponse {
        private boolean success;
        private String message;
        private String documentId;
    }

    @PostMapping("/save")
    public ResponseEntity<SaveDiaryResponse> saveDiary(@RequestBody SaveDiaryRequest request) {
        if (request == null || !hasContent(request.getContent())) {
            return invalidSaveResponse("日记内容不能为空");
        }
        if (hasUserId(request.getUserId())) {
            return invalidSaveResponse("不能通过请求指定用户身份");
        }

        try {
            DiaryEntry entry = diaryService.createDiary(
                    request.getContent(), request.getMood(), request.getTags());
            SaveDiaryResponse response = successResponse(
                    "日记保存成功，已保存到日记库中", entry.id().toString());
            return ResponseEntity.ok(response);
        } catch (RuntimeException exception) {
            log.error("保存日记失败，异常类型: {}", exception.getClass().getSimpleName());
            return ResponseEntity.ok(failureResponse("日记保存失败，请稍后重试"));
        }
    }

    @PostMapping("/quick-save")
    public ResponseEntity<SaveDiaryResponse> quickSaveDiary(@RequestParam String content) {
        if (!hasContent(content)) {
            return invalidSaveResponse("日记内容不能为空");
        }
        try {
            DiaryEntry entry = diaryService.createDiary(content, null, null);
            return ResponseEntity.ok(successResponse("日记保存成功", entry.id().toString()));
        } catch (RuntimeException exception) {
            log.error("快速保存日记失败，异常类型: {}", exception.getClass().getSimpleName());
            return ResponseEntity.ok(failureResponse("日记保存失败，请稍后重试"));
        }
    }

    @GetMapping
    public List<DiaryEntry> listDiaries() {
        return diaryService.listDiaries();
    }

    @GetMapping("/{id}")
    public ResponseEntity<DiaryEntry> getDiary(@PathVariable UUID id) {
        return diaryService.getDiary(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateDiary(
            @PathVariable UUID id,
            @RequestBody SaveDiaryRequest request) {
        if (request == null || !hasContent(request.getContent())) {
            return ResponseEntity.badRequest().body("日记内容不能为空");
        }
        if (hasUserId(request.getUserId())) {
            return ResponseEntity.badRequest().body("不能通过请求指定用户身份");
        }
        return diaryService.updateDiary(id, request.getContent(), request.getMood(), request.getTags())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDiary(@PathVariable UUID id) {
        return diaryService.deleteDiary(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    private boolean hasContent(String content) {
        return content != null && !content.trim().isEmpty();
    }

    private boolean hasUserId(String userId) {
        return userId != null && !userId.isBlank();
    }

    private ResponseEntity<SaveDiaryResponse> invalidSaveResponse(String message) {
        return ResponseEntity.badRequest().body(failureResponse(message));
    }

    private SaveDiaryResponse successResponse(String message, String documentId) {
        SaveDiaryResponse response = new SaveDiaryResponse();
        response.setSuccess(true);
        response.setMessage(message);
        response.setDocumentId(documentId);
        return response;
    }

    private SaveDiaryResponse failureResponse(String message) {
        SaveDiaryResponse response = new SaveDiaryResponse();
        response.setSuccess(false);
        response.setMessage(message);
        return response;
    }
}
