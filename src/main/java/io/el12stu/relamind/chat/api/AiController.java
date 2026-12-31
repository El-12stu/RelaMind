package io.el12stu.relamind.chat.api;

import io.el12stu.relamind.agent.task.TaskService;
import io.el12stu.relamind.chat.application.ChatMode;
import io.el12stu.relamind.chat.application.RelaMindApp;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@RestController
@RequestMapping("/ai")
public class AiController {
    private final RelaMindApp chat;
    private final TaskService tasks;

    public AiController(RelaMindApp chat, TaskService tasks) {
        this.chat = chat;
        this.tasks = tasks;
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatStreamEvent>> chat(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            return Flux.just(event("error", "消息不能为空"));
        }
        return Mono.fromCallable(() -> chat.resolveMode(request.message(), request.mode()))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(mode -> switch (mode) {
                    case TASK -> Flux.just(event("task", tasks.createReviewFromChat(request.message()).id().toString()));
                    case DIARY_REVIEW -> tokens(chat.doChatWithRagByStream(request.message(), request.chatId()));
                    case AUTO, CHAT -> tokens(chat.doChatByStream(request.message(), request.chatId()));
                }).concatWithValues(event("done", ""))
                .onErrorResume(error -> Flux.just(event("error", error instanceof IllegalArgumentException
                        ? error.getMessage() : "对话暂时失败，请稍后重试。")));
    }

    private Flux<ServerSentEvent<ChatStreamEvent>> tokens(Flux<String> tokens) {
        return tokens.filter(chunk -> !"[DONE]".equals(chunk)).map(chunk -> event("token", chunk));
    }

    private ServerSentEvent<ChatStreamEvent> event(String type, String content) {
        return ServerSentEvent.builder(new ChatStreamEvent(type, content)).event(type).build();
    }

    public record ChatRequest(String message, String chatId, ChatMode mode) {
        public ChatRequest(String message, String chatId) {
            this(message, chatId, ChatMode.AUTO);
        }
    }

    public record ChatStreamEvent(String type, String content) {}
}
