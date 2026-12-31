package io.el12stu.relamind.agent;

import io.el12stu.relamind.privacy.PiiRedactionContext;
import io.el12stu.relamind.privacy.PiiRedactor;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManusAgentTest {

    @Test
    void delegatesMultiTurnToolLoopToSpringAiToolCallingAdvisor() {
        ToolCallback callback = mock(ToolCallback.class);
        ToolDefinition definition = ToolDefinition.builder()
                .name("safeTool")
                .description("A test tool")
                .inputSchema("{}")
                .build();
        when(callback.getToolDefinition()).thenReturn(definition);
        when(callback.getToolMetadata()).thenReturn(ToolMetadata.builder().build());
        when(callback.call(anyString(), any(ToolContext.class))).thenReturn("{\"ok\":true}");

        ChatModel chatModel = mock(ChatModel.class);
        OpenAiChatOptions modelOptions = OpenAiChatOptions.builder()
                .model("test-model")
                .build();
        when(chatModel.getDefaultOptions()).thenReturn(modelOptions);
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder()
                .model("test-model")
                .build());
        AssistantMessage toolRequest = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(
                        "call-1", "function", "safeTool", "{}")))
                .build();
        AssistantMessage finalAnswer = AssistantMessage.builder()
                .content("The task is complete.")
                .build();
        doReturn(
                new ChatResponse(List.of(new Generation(toolRequest))),
                new ChatResponse(List.of(new Generation(finalAnswer))))
                .when(chatModel)
                .call(any(Prompt.class));

        Manus manus = new Manus(new ToolCallback[]{callback}, chatModel, redactionContext(), "", 20);

        assertEquals("The task is complete.", manus.run("Use the test tool."));

        verify(callback).call(eq("{}"), any(ToolContext.class));
        verify(chatModel, times(2)).call(any(Prompt.class));
    }

    @Test
    void streamsSafeToolProgressAndFinalAnswerForPrimaryTaskRoute() {
        ToolCallback callback = mock(ToolCallback.class);
        ToolDefinition definition = ToolDefinition.builder()
                .name("safeTool")
                .description("A test tool")
                .inputSchema("{}")
                .build();
        when(callback.getToolDefinition()).thenReturn(definition);
        when(callback.getToolMetadata()).thenReturn(ToolMetadata.builder().build());
        when(callback.call(anyString(), any(ToolContext.class))).thenReturn("{\"ok\":true}");

        ChatModel chatModel = mock(ChatModel.class);
        OpenAiChatOptions modelOptions = OpenAiChatOptions.builder()
                .model("test-model")
                .build();
        when(chatModel.getDefaultOptions()).thenReturn(modelOptions);
        when(chatModel.getOptions()).thenReturn(modelOptions);
        AssistantMessage toolRequest = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(
                        "call-1", "function", "safeTool", "{}")))
                .build();
        AssistantMessage finalAnswer = AssistantMessage.builder()
                .content("The task is complete.")
                .build();
        doReturn(
                new ChatResponse(List.of(new Generation(toolRequest))),
                new ChatResponse(List.of(new Generation(finalAnswer))))
                .when(chatModel)
                .call(any(Prompt.class));

        Manus manus = new Manus(new ToolCallback[]{callback}, chatModel, redactionContext(), "", 20);

        List<String> chunks = manus.runByStream("Use the test tool.")
                .collectList()
                .block();

        assertEquals("开始处理这个任务。\n", chunks.getFirst());
        assertTrue(chunks.stream().anyMatch(chunk -> chunk.contains("正在调用工具「safeTool」")));
        assertTrue(chunks.stream().anyMatch(chunk -> chunk.contains("工具「safeTool」已完成")));
        assertTrue(chunks.contains("The task is complete."));
        assertEquals("[DONE]", chunks.getLast());
    }

    @Test
    void disablesDeepSeekThinkingForToolCallingRequests() {
        ChatModel chatModel = mock(ChatModel.class);
        OpenAiChatOptions modelOptions = OpenAiChatOptions.builder()
                .model("deepseek-flash")
                .build();
        when(chatModel.getDefaultOptions()).thenReturn(modelOptions);
        when(chatModel.getOptions()).thenReturn(modelOptions);
        doReturn(new ChatResponse(List.of(new Generation(
                AssistantMessage.builder().content("Done.").build()))))
                .when(chatModel)
                .call(any(Prompt.class));

        Manus manus = new Manus(
                new ToolCallback[0],
                chatModel,
                redactionContext(),
                "https://api.deepseek.com",
                20);

        assertTrue(manus.run("Complete the request.").contains("Done."));

        var promptCaptor = forClass(Prompt.class);
        verify(chatModel).call(promptCaptor.capture());
        OpenAiChatOptions options = (OpenAiChatOptions) promptCaptor.getValue().getOptions();
        assertEquals(Map.of("thinking", Map.of("type", "disabled")), options.getExtraBody());
    }

    @Test
    void redactsToolArgumentsBeforeTheyReachAConnector() {
        ToolCallback callback = mock(ToolCallback.class);
        when(callback.getToolDefinition()).thenReturn(ToolDefinition.builder()
                .name("safeTool")
                .description("A test tool")
                .inputSchema("{}")
                .build());
        when(callback.getToolMetadata()).thenReturn(ToolMetadata.builder().build());
        when(callback.call(anyString(), any(ToolContext.class))).thenReturn("{\"ok\":true}");

        ChatModel chatModel = mock(ChatModel.class);
        OpenAiChatOptions modelOptions = OpenAiChatOptions.builder().model("test-model").build();
        when(chatModel.getDefaultOptions()).thenReturn(modelOptions);
        when(chatModel.getOptions()).thenReturn(modelOptions);
        AssistantMessage toolRequest = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(
                        "call-1",
                        "function",
                        "safeTool",
                        "{\"phone\":\"13800138000\"}")))
                .build();
        doReturn(
                new ChatResponse(List.of(new Generation(toolRequest))),
                new ChatResponse(List.of(new Generation(new AssistantMessage("Done.")))))
                .when(chatModel)
                .call(any(Prompt.class));

        Manus manus = new Manus(new ToolCallback[]{callback}, chatModel, redactionContext(), "", 20);

        assertEquals("Done.", manus.run("Search for the supplied contact."));

        var inputCaptor = forClass(String.class);
        verify(callback).call(inputCaptor.capture(), any(ToolContext.class));
        assertTrue(inputCaptor.getValue().contains("RM_PII_"));
        org.junit.jupiter.api.Assertions.assertFalse(inputCaptor.getValue().contains("13800138000"));
    }

    @Test
    void rejectsToolCallBudgetsOutsideSupportedRange() {
        ChatModel chatModel = mock(ChatModel.class);

        assertThrows(IllegalArgumentException.class,
                () -> new Manus(new ToolCallback[0], chatModel, redactionContext(), "", 0));
        assertThrows(IllegalArgumentException.class,
                () -> new Manus(new ToolCallback[0], chatModel, redactionContext(), "", 101));
    }

    private static PiiRedactionContext redactionContext() {
        return new PiiRedactionContext(new PiiRedactor(""));
    }
}
