package io.el12stu.relamind.creative.api;

import io.el12stu.relamind.creative.model.MemoryVideoRequest;
import io.el12stu.relamind.creative.application.GeminiOmniVideoProvider;
import io.el12stu.relamind.creative.application.MemoryVideoService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MemoryVideoControllerTest {

    @Test
    void statusExposesConfigurationWithoutExposingCredential() {
        MemoryVideoService service = mock(MemoryVideoService.class);
        GeminiOmniVideoProvider provider = mock(GeminiOmniVideoProvider.class);
        when(provider.isConfigured()).thenReturn(false);
        when(provider.model()).thenReturn("gemini-omni-1.2-flash");
        MemoryVideoController controller = new MemoryVideoController(service, provider);

        var status = controller.status();

        assertEquals(false, status.get("configured"));
        assertEquals("Gemini Omni", status.get("provider"));
        assertEquals("gemini-omni-1.2-flash", status.get("model"));
        assertEquals(3, status.size());
    }

    @Test
    void missingVideoConfigurationIsReturnedAsServiceUnavailable() throws Exception {
        MemoryVideoService service = mock(MemoryVideoService.class);
        GeminiOmniVideoProvider provider = mock(GeminiOmniVideoProvider.class);
        when(service.generate(org.mockito.ArgumentMatchers.any(MemoryVideoRequest.class)))
                .thenThrow(new GeminiOmniVideoProvider.VideoGenerationUnavailableException(
                        "视频生成还没有配置 Gemini API 密钥。请先配置 GEMINI_API_KEY。"));
        MemoryVideoController controller = new MemoryVideoController(service, provider);
        MemoryVideoRequest request = new MemoryVideoRequest(
                true, "paper-cut", "", List.of(), List.of());

        Callable<ResponseEntity<?>> call = controller.generate(request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, call.call().getStatusCode());
    }
}
