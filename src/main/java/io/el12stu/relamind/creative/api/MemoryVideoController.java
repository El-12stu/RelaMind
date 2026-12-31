package io.el12stu.relamind.creative.api;

import io.el12stu.relamind.creative.model.MemoryVideoRequest;
import io.el12stu.relamind.creative.model.MemoryVideoResponse;
import io.el12stu.relamind.creative.application.GeminiOmniVideoProvider;
import io.el12stu.relamind.creative.application.GeminiOmniVideoProvider.VideoGenerationProviderException;
import io.el12stu.relamind.creative.application.GeminiOmniVideoProvider.VideoGenerationUnavailableException;
import io.el12stu.relamind.creative.application.MemoryVideoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.Callable;

@RestController
@RequestMapping("/creative/video")
@Slf4j
public class MemoryVideoController {

    private final MemoryVideoService memoryVideoService;
    private final GeminiOmniVideoProvider videoProvider;

    public MemoryVideoController(
            MemoryVideoService memoryVideoService,
            GeminiOmniVideoProvider videoProvider) {
        this.memoryVideoService = memoryVideoService;
        this.videoProvider = videoProvider;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "configured", videoProvider.isConfigured(),
                "provider", "Gemini Omni",
                "model", videoProvider.model());
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Callable<ResponseEntity<?>> generate(@RequestBody MemoryVideoRequest request) {
        return () -> {
            try {
                MemoryVideoResponse response = memoryVideoService.generate(request);
                return ResponseEntity.ok(response);
            } catch (IllegalArgumentException exception) {
                return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
            } catch (VideoGenerationUnavailableException exception) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(Map.of("message", exception.getMessage()));
            } catch (VideoGenerationProviderException exception) {
                log.warn("Memory video provider request failed; type={}",
                        exception.getClass().getSimpleName());
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body(Map.of("message", exception.getMessage()));
            } catch (RuntimeException exception) {
                log.warn("Memory video generation failed; type={}",
                        exception.getClass().getSimpleName());
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("message", "短片生成失败，请稍后重试。"));
            }
        };
    }
}
