package io.el12stu.relamind.chat.api;

import io.el12stu.relamind.agent.Manus;
import io.el12stu.relamind.chat.application.ChatMode;
import io.el12stu.relamind.chat.application.RelaMindApp;
import jakarta.inject.Provider;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

/**
 * AI 聊天控制器
 * 
 * 产品接口设计：
 * 1. /ai/chat - 主聊天接口（智能路由，推荐使用）
 * 2. /ai/manus - 高级智能体接口（复杂任务）
 * 
 * 内部接口（用于调试/测试，不建议前端直接使用）：
 * - /ai/internal/* - 底层接口
 */
@RestController
@RequestMapping("/ai")
public class AiController {

    public record ChatRequest(String message, String chatId, ChatMode mode) {
        public ChatRequest(String message, String chatId) {
            this(message, chatId, ChatMode.AUTO);
        }
    }

    public record ChatStreamEvent(String type, String content) {}

    private final RelaMindApp relaMindApp;
    private final Provider<Manus> manusProvider;

    public AiController(RelaMindApp relaMindApp, Provider<Manus> manusProvider) {
        this.relaMindApp = relaMindApp;
        this.manusProvider = manusProvider;
    }

    // ==================== 产品接口 ====================

    /**
     * 主聊天接口 - 智能路由（推荐使用）
     * 
     * 功能：
     * - 自动识别用户意图（普通聊天 / 历史查询 / 工具调用）
     * - 自动选择最合适的处理方式
     * - 支持工具调用（搜索、下载、生成文件等）
     * - 支持历史记录检索（RAG）
     * 
     * 使用场景：
     * - 日常聊天、情感陪伴
     * - 查询历史记录："我去年这个时候在做什么？"
     * - 需要工具调用："帮我搜索一下今天的天气"
     * 
     * @param message 用户消息
     * @param chatId 会话ID（用于多轮对话记忆）
     * @return SSE 流式响应
     */
    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatStreamEvent>> chat(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            return Flux.just(event("error", "消息不能为空"));
        }

        return Flux.defer(() -> relaMindApp.smartChatByStream(
                        request.message(), request.chatId(), request.mode()))
                .filter(chunk -> !"[DONE]".equals(chunk))
                .map(chunk -> event("token", chunk))
                .concatWithValues(event("done", ""))
                .onErrorResume(error -> {
                    if (error instanceof IllegalArgumentException) {
                        return Flux.just(event("error", error.getMessage()));
                    }
                    return Flux.just(event("error", "对话暂时失败，请稍后重试。"));
                });
    }

    /**
     * 主聊天接口 - 同步版本（用于测试或简单场景）
     */
    @PostMapping(value = "/chat/sync", consumes = MediaType.APPLICATION_JSON_VALUE)
    public String chatSync(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "消息不能为空");
        }
        return relaMindApp.smartChat(request.message(), request.chatId(), request.mode());
    }

    /**
     * 高级智能体接口 - Manus
     * 
     * 功能：
     * - 自主规划复杂任务
     * - 多步骤推理和执行
     * - 适合需要多工具协作的复杂场景
     * 
     * 使用场景：
     * - 制定完整的计划（如"帮我制定一个周末约会计划"）
     * - 需要多步骤操作的任务
     * 
     * @param message 用户消息
     * @return SSE 流式响应
     */
    @GetMapping("/manus")
    public SseEmitter manus(String message) {
        Manus manus = manusProvider.get();
        return manus.runStream(message);
    }

    private ServerSentEvent<ChatStreamEvent> event(String type, String content) {
        return ServerSentEvent.<ChatStreamEvent>builder()
                .event(type)
                .data(new ChatStreamEvent(type, content))
                .build();
    }

    // ==================== 内部接口（用于调试/测试）====================

    /**
     * 内部接口 - 普通聊天（不使用智能路由）
     * 仅用于调试，不建议前端使用
     */
    @GetMapping("/internal/chat/simple")
    public String internalSimpleChat(String message, String chatId) {
        return relaMindApp.doChat(message, chatId);
    }

    /**
     * 内部接口 - RAG 查询（强制使用 RAG）
     * 仅用于调试，不建议前端使用
     */
    @GetMapping("/internal/chat/rag")
    public String internalRagChat(String message, String chatId) {
        return relaMindApp.doChatWithRag(message, chatId);
    }

    /**
     * 内部接口 - 工具调用（强制使用工具）
     * 仅用于调试，不建议前端使用
     */
    @GetMapping("/internal/chat/tools")
    public String internalToolsChat(String message, String chatId) {
        return relaMindApp.doChatWithTools(message, chatId);
    }

    // ==================== 兼容旧接口（逐步废弃）====================
    
    /**
     * @deprecated 请使用 /ai/chat 替代
     */
    @Deprecated
    @GetMapping(value = "/RelaMind_app/chat/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> doChatWithRelaMindAppSSE(String message, String chatId) {
        return relaMindApp.doChatByStream(message, chatId);
    }

    /**
     * @deprecated 请使用 /ai/manus 替代
     */
    @Deprecated
    @GetMapping("/manus/chat")
    public SseEmitter doChatWithManus(String message) {
        Manus manus = manusProvider.get();
        return manus.runStream(message);
    }
}


