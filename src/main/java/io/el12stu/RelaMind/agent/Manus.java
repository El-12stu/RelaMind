package io.el12stu.RelaMind.agent;

import io.el12stu.RelaMind.advisor.MyLoggerAdvisor;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.observation.DefaultAdvisorObservationConvention;
import org.springframework.ai.chat.client.observation.DefaultChatClientObservationConvention;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Scope;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Complex-task assistant backed by Spring AI's multi-turn tool-calling advisor.
 */
@Component
@Scope("prototype")
public class Manus {

    private static final int MAX_TOOL_CALLS = 20;

    private static final String SYSTEM_PROMPT = """
            You are RelaMind's task assistant. Complete the user's request efficiently.
            Use the provided tools only when they are needed. After the requested work is
            complete, give a concise final answer. Do not expose hidden reasoning.
            """;

    private final ChatClient chatClient;
    private final AtomicInteger stepCounter = new AtomicInteger();
    private final AtomicReference<ProgressSink> progressSink = new AtomicReference<>();
    private final CopyOnWriteArrayList<String> executedTools = new CopyOnWriteArrayList<>();

    public Manus(
            ToolCallback[] allTools,
            ChatModel chatModel,
            @Value("${spring.ai.openai.base-url:}") String openAiBaseUrl) {
        ToolCallback[] observedTools = Arrays.stream(allTools)
                .map(callback -> new ObservedToolCallback(
                        callback, progressSink, stepCounter, executedTools))
                .toArray(ToolCallback[]::new);

        ToolCallingManager toolCallingManager = ToolCallingManager.builder()
                .toolCallbackResolver(new StaticToolCallbackResolver(Arrays.asList(observedTools)))
                .maxTotalToolCalls(MAX_TOOL_CALLS)
                .build();

        ChatClient.Builder builder = ChatClient.builder(
                        chatModel,
                        ObservationRegistry.NOOP,
                        new DefaultChatClientObservationConvention(),
                        new DefaultAdvisorObservationConvention(),
                        ToolCallingAdvisor.builder().toolCallingManager(toolCallingManager))
                .defaultToolCallbacks(observedTools)
                .defaultAdvisors(new MyLoggerAdvisor());

        if (chatModel.getDefaultOptions() instanceof OpenAiChatOptions openAiOptions) {
            var optionsBuilder = openAiOptions.mutate();
            if (openAiBaseUrl != null
                    && openAiBaseUrl.toLowerCase().contains("deepseek.com")) {
                optionsBuilder.extraBody(Map.of("thinking", Map.of("type", "disabled")));
            }
            builder.defaultOptions(optionsBuilder);
        }

        this.chatClient = builder.build();
    }

    /**
     * Runs a task synchronously. The ChatClient's ToolCallingAdvisor owns the
     * complete model/tool/model loop.
     */
    public String run(String userPrompt) {
        requirePrompt(userPrompt);
        resetRunState();
        String answer = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(userPrompt)
                .call()
                .content();
        return answer == null ? "" : answer;
    }

    /**
     * Streams tool progress and the final answer as the existing JSON SSE shape.
     * Tool arguments and model reasoning are never sent to the browser.
     */
    public SseEmitter runStream(String userPrompt) {
        SseEmitter emitter = new SseEmitter(300_000L);
        if (!StringUtils.hasText(userPrompt)) {
            send(emitter, Map.of(
                    "step", 0,
                    "action", "执行错误",
                    "error", "消息不能为空"));
            emitter.complete();
            return emitter;
        }

        resetRunState();
        progressSink.set(payload -> send(emitter, payload));

        Thread.startVirtualThread(() -> {
            try {
                send(emitter, Map.of("step", 0, "action", "开始任务"));
                String answer = run(userPrompt);
                Map<String, Object> completed = new LinkedHashMap<>();
                completed.put("step", stepCounter.get() + 1);
                completed.put("action", "任务完成");
                completed.put("tools", List.copyOf(executedTools));
                completed.put("answer", answer);
                send(emitter, completed);
                send(emitter, "[DONE]");
                emitter.complete();
            } catch (Exception e) {
                Map<String, Object> failed = new LinkedHashMap<>();
                failed.put("step", stepCounter.get());
                failed.put("action", "执行错误");
                failed.put("error", "任务执行失败，请稍后重试。");
                send(emitter, failed);
                send(emitter, "[DONE]");
                emitter.complete();
            } finally {
                progressSink.set(null);
            }
        });

        emitter.onTimeout(() -> progressSink.set(null));
        emitter.onCompletion(() -> progressSink.set(null));
        return emitter;
    }

    private void requirePrompt(String userPrompt) {
        if (!StringUtils.hasText(userPrompt)) {
            throw new IllegalArgumentException("消息不能为空");
        }
    }

    private void resetRunState() {
        stepCounter.set(0);
        executedTools.clear();
    }

    private static void send(SseEmitter emitter, Object payload) {
        try {
            emitter.send(SseEmitter.event().data(payload));
        } catch (IOException | IllegalStateException ignored) {
            // A disconnected browser must not expose tool arguments or model output in logs.
        }
    }

    @FunctionalInterface
    private interface ProgressSink {
        void accept(Map<String, Object> event);
    }

    private static final class ObservedToolCallback implements ToolCallback {

        private final ToolCallback delegate;
        private final AtomicReference<ProgressSink> progressSink;
        private final AtomicInteger stepCounter;
        private final List<String> executedTools;

        private ObservedToolCallback(
                ToolCallback delegate,
                AtomicReference<ProgressSink> progressSink,
                AtomicInteger stepCounter,
                List<String> executedTools) {
            this.delegate = delegate;
            this.progressSink = progressSink;
            this.stepCounter = stepCounter;
            this.executedTools = executedTools;
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return delegate.getToolDefinition();
        }

        @Override
        public ToolMetadata getToolMetadata() {
            return delegate.getToolMetadata();
        }

        @Override
        public String call(String input) {
            return execute(input, null);
        }

        @Override
        public String call(String input, @Nullable ToolContext toolContext) {
            return execute(input, toolContext);
        }

        private String execute(String input, @Nullable ToolContext toolContext) {
            String toolName = delegate.getToolDefinition().name();
            int step = stepCounter.incrementAndGet();
            executedTools.add(toolName);
            publish(step, "调用工具", toolName);
            try {
                String result = toolContext == null
                        ? delegate.call(input)
                        : delegate.call(input, toolContext);
                publish(step, "工具执行完成", toolName);
                return result;
            } catch (RuntimeException e) {
                publish(step, "工具执行失败", toolName);
                throw e;
            }
        }

        private void publish(int step, String action, String toolName) {
            ProgressSink sink = progressSink.get();
            if (sink == null) {
                return;
            }
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("step", step);
            event.put("action", action);
            event.put("tools", List.of(toolName));
            sink.accept(event);
        }
    }
}
