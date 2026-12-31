package io.el12stu.relamind.creative.application;

import io.el12stu.relamind.creative.model.MemoryVideoRequest;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemoryVideoServiceTest {

    @Test
    void requiresExplicitConsentBeforeSendingAnySourceText() {
        ChatModel chatModel = mock(ChatModel.class);
        GeminiOmniVideoProvider provider = mock(GeminiOmniVideoProvider.class);
        MemoryVideoService service = new MemoryVideoService(chatModel, provider);
        MemoryVideoRequest request = new MemoryVideoRequest(
                false,
                "paper-cut",
                "",
                List.of(new MemoryVideoRequest.DiaryMoment(
                        "2026-12-29", "calm", List.of("成长"), "今天散步了。")),
                List.of());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> service.generate(request));

        assertEquals("请先确认所选资料可以发送给 AI 服务处理。", exception.getMessage());
        verify(provider, never()).generate(org.mockito.ArgumentMatchers.anyString());
        verify(provider, never()).isConfigured();
    }

    @Test
    void checksVideoProviderBeforeSendingSelectedSourcesToTheChatModel() {
        ChatModel chatModel = mock(ChatModel.class);
        GeminiOmniVideoProvider provider = mock(GeminiOmniVideoProvider.class);
        when(provider.isConfigured()).thenReturn(false);
        MemoryVideoService service = new MemoryVideoService(chatModel, provider);
        MemoryVideoRequest request = new MemoryVideoRequest(
                true,
                "paper-cut",
                "",
                List.of(new MemoryVideoRequest.DiaryMoment(
                        "2026-12-29", "calm", List.of(), "今天散步了。")),
                List.of());

        assertThrows(
                GeminiOmniVideoProvider.VideoGenerationUnavailableException.class,
                () -> service.generate(request));

        verify(provider, never()).generate(org.mockito.ArgumentMatchers.anyString());
    }
}
