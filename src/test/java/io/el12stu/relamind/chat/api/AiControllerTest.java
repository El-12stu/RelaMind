package io.el12stu.relamind.chat.api;

import io.el12stu.relamind.agent.Manus;
import io.el12stu.relamind.chat.application.ChatMode;
import io.el12stu.relamind.chat.application.RelaMindApp;
import jakarta.inject.Provider;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.web.servlet.MvcResult;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class AiControllerTest {

    private final RelaMindApp relaMindApp = mock(RelaMindApp.class);
    private final Provider<Manus> manusProvider = mock(Provider.class);
    private final AiController controller = new AiController(relaMindApp, manusProvider);

    @Test
    void emitsTokenAndTerminalEventsForPostChatStream() {
        when(relaMindApp.smartChatByStream("hello", "chat-1", ChatMode.AUTO))
                .thenReturn(Flux.just("Hi", "[DONE]"));

        List<ServerSentEvent<AiController.ChatStreamEvent>> events =
                controller.chat(new AiController.ChatRequest("hello", "chat-1"))
                        .collectList()
                        .block();

        assertEquals(List.of("token", "done"), events.stream().map(ServerSentEvent::event).toList());
        assertEquals("Hi", events.get(0).data().content());
        assertEquals("", events.get(1).data().content());
    }

    @Test
    void returnsGenericErrorEventWhenModelFails() {
        when(relaMindApp.smartChatByStream("hello", "chat-1", ChatMode.AUTO))
                .thenReturn(Flux.error(new IllegalStateException("provider secret")));

        List<ServerSentEvent<AiController.ChatStreamEvent>> events =
                controller.chat(new AiController.ChatRequest("hello", "chat-1"))
                        .collectList()
                        .block();

        assertEquals(1, events.size());
        assertEquals("error", events.getFirst().event());
        assertEquals("对话暂时失败，请稍后重试。", events.getFirst().data().content());
    }

    @Test
    void rejectsBlankInputBeforeCallingTheChatService() {
        List<ServerSentEvent<AiController.ChatStreamEvent>> events =
                controller.chat(new AiController.ChatRequest(" ", "chat-1"))
                        .collectList()
                        .block();

        assertEquals("error", events.getFirst().event());
        assertEquals("消息不能为空", events.getFirst().data().content());
    }

    @Test
    void postEndpointSerializesTypedServerSentEvents() throws Exception {
        when(relaMindApp.smartChatByStream("hello", "chat-1", ChatMode.DIARY_REVIEW))
                .thenReturn(Flux.just("Hi", "[DONE]"));

        var mockMvc = standaloneSetup(controller).build();
        MvcResult pending = mockMvc.perform(post("/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .content("{\"message\":\"hello\",\"chatId\":\"chat-1\",\"mode\":\"DIARY_REVIEW\"}"))
                .andExpect(status().isOk())
                .andReturn();

        MvcResult completed = mockMvc.perform(asyncDispatch(pending)).andReturn();
        String body = completed.getResponse().getContentAsString();

        assertTrue(body.contains("event:token"));
        assertTrue(body.contains("\"type\":\"token\""));
        assertTrue(body.contains("\"content\":\"Hi\""));
        assertTrue(body.contains("event:done"));
    }

    @Test
    void cancellingTheResponseSubscriptionCancelsTheModelStream() {
        AtomicBoolean cancelled = new AtomicBoolean();
        when(relaMindApp.smartChatByStream("hello", "chat-1", ChatMode.AUTO))
                .thenReturn(Flux.<String>create(sink -> {
                    sink.onCancel(() -> cancelled.set(true));
                    sink.next("Hi");
                }));

        var subscription = controller.chat(new AiController.ChatRequest("hello", "chat-1"))
                .subscribe();
        subscription.dispose();

        assertTrue(cancelled.get());
    }

    @Test
    void forwardsAnExplicitChatModeToTheApplicationRouter() {
        when(relaMindApp.smartChatByStream("review my diary", "chat-2", ChatMode.DIARY_REVIEW))
                .thenReturn(Flux.just("A diary-backed answer", "[DONE]"));

        List<ServerSentEvent<AiController.ChatStreamEvent>> events =
                controller.chat(new AiController.ChatRequest(
                                "review my diary", "chat-2", ChatMode.DIARY_REVIEW))
                        .collectList()
                        .block();

        assertEquals("A diary-backed answer", events.getFirst().data().content());
    }
}
