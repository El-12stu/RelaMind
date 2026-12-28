package io.el12stu.RelaMind.agent;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ToolCallAgentTest {

    @Test
    void executesModelRequestedToolThroughSpringAiToolCallingManager() {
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
        AssistantMessage toolRequest = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(
                        "call-1", "function", "safeTool", "{}")))
                .build();
        doReturn(new ChatResponse(List.of(new Generation(toolRequest))))
                .when(chatModel).call(any(Prompt.class));

        ToolCallAgent agent = new ToolCallAgent(new ToolCallback[]{callback}, chatModel);
        agent.setSystemPrompt("Use only the provided tool.");
        agent.setMessageList(new java.util.ArrayList<>(List.of(new UserMessage("run the test tool"))));

        assertTrue(agent.think());
        String result = agent.act();

        assertTrue(result.contains("safeTool"));
        verify(callback).call(eq("{}"), any(ToolContext.class));
        var promptCaptor = forClass(Prompt.class);
        verify(chatModel).call(promptCaptor.capture());
        ToolCallingChatOptions options =
                (ToolCallingChatOptions) promptCaptor.getValue().getOptions();
        assertSame(callback, options.getToolCallbacks().getFirst());
    }

    @Test
    void disablesDeepSeekThinkingForManualToolCallingLoop() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.getDefaultOptions()).thenReturn(
                OpenAiChatOptions.builder().model("deepseek-flash").build());

        ToolCallAgent agent = new ToolCallAgent(
                new ToolCallback[0], chatModel, "https://api.deepseek.com");

        OpenAiChatOptions options = (OpenAiChatOptions) agent.getChatOptions();
        assertEquals(Map.of("thinking", Map.of("type", "disabled")), options.getExtraBody());
    }
}
