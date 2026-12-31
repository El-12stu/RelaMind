package io.el12stu.relamind.privacy;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.ReasoningPart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.chat.messages.part.ToolResultPart;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.ChatOptions;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Applies local text masking at the provider-neutral Spring AI chat boundary.
 */
final class PiiGuardedChatModel implements ChatModel {

    private final ChatModel delegate;
    private final PiiRedactionContext redactionContext;

    PiiGuardedChatModel(ChatModel delegate, PiiRedactionContext redactionContext) {
        this.delegate = delegate;
        this.redactionContext = redactionContext;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        PiiRedactor.Session session = redactionContext.currentOrNewSession();
        ChatResponse response = delegate.call(sanitize(prompt, session));
        return restoreAssistantText(response, session);
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.defer(() -> {
            PiiRedactor.Session session = redactionContext.currentOrNewSession();
            Prompt safePrompt = sanitize(prompt, session);
            StreamingRestorer restorer = new StreamingRestorer(session);
            return delegate.stream(safePrompt)
                    .map(restorer::restore)
                    .concatWith(Flux.defer(() -> Flux.fromIterable(restorer.flush())));
        });
    }

    @Override
    public ChatOptions getOptions() {
        return delegate.getOptions();
    }

    @Override
    public ChatOptions getDefaultOptions() {
        return delegate.getDefaultOptions();
    }

    private Prompt sanitize(Prompt prompt, PiiRedactor.Session session) {
        List<Message> safeMessages = prompt.getInstructions().stream()
                .map(message -> sanitize(message, session))
                .toList();
        return new Prompt(safeMessages, prompt.getOptions());
    }

    private Message sanitize(Message message, PiiRedactor.Session session) {
        if (message instanceof SystemMessage systemMessage) {
            String text = session.redact(systemMessage.getText()).text();
            Map<String, Object> metadata = sanitizeMap(systemMessage.getMetadata(), session);
            return Objects.equals(text, systemMessage.getText())
                    && metadata.equals(systemMessage.getMetadata())
                    ? message
                    : systemMessage.mutate()
                            .text(text)
                            .metadata(metadata)
                            .build();
        }
        if (message instanceof UserMessage userMessage) {
            String text = session.redact(userMessage.getText()).text();
            Map<String, Object> metadata = sanitizeMap(userMessage.getMetadata(), session);
            return Objects.equals(text, userMessage.getText())
                    && metadata.equals(userMessage.getMetadata())
                    ? message
                    : userMessage.mutate()
                            .text(text)
                            .metadata(metadata)
                            .build();
        }
        if (message instanceof AssistantMessage assistantMessage) {
            String text = session.redact(assistantMessage.getText()).text();
            List<AssistantMessage.ToolCall> safeCalls = assistantMessage.getToolCalls().stream()
                    .map(toolCall -> new AssistantMessage.ToolCall(
                            toolCall.id(),
                            toolCall.type(),
                            toolCall.name(),
                            session.redact(toolCall.arguments()).text()))
                    .toList();
            List<ReasoningPart> safeReasoning = assistantMessage.getReasoning().stream()
                    .map(reasoning -> new ReasoningPart(
                            session.redact(reasoning.text()).text(),
                            session.redact(reasoning.summary()).text(),
                            reasoning.payload(),
                            sanitizeStringMap(reasoning.attributes(), session)))
                    .toList();
            Map<String, Object> metadata = sanitizeMap(assistantMessage.getMetadata(), session);
            boolean changed = !Objects.equals(text, assistantMessage.getText())
                    || !safeCalls.equals(assistantMessage.getToolCalls())
                    || !safeReasoning.equals(assistantMessage.getReasoning())
                    || !metadata.equals(assistantMessage.getMetadata());
            if (!changed) {
                return message;
            }
            return assistantMessage.mutate()
                    .content(text)
                    .toolCalls(safeCalls)
                    .reasoning(safeReasoning)
                    .properties(metadata)
                    .build();
        }
        if (message instanceof ToolResponseMessage toolMessage) {
            List<ToolResultPart> safeResults = toolMessage.getResults().stream()
                    .map(result -> sanitize(result, session))
                    .toList();
            if (safeResults.equals(toolMessage.getResults())) {
                return message;
            }
            return ToolResponseMessage.builder()
                    .results(safeResults)
                    .metadata(sanitizeMap(toolMessage.getMetadata(), session))
                    .build();
        }
        String text = message instanceof org.springframework.ai.chat.messages.AbstractMessage abstractMessage
                ? abstractMessage.getText()
                : null;
        if (text != null && !session.redact(text).text().equals(text)) {
            throw new IllegalStateException(
                    "Cannot safely redact an unsupported Spring AI message type: "
                            + message.getClass().getName());
        }
        return message;
    }

    private ToolResultPart sanitize(ToolResultPart result, PiiRedactor.Session session) {
        List<MessagePart> content = result.content().stream()
                .map(part -> part instanceof TextPart textPart
                        ? new TextPart(
                                session.redact(textPart.text()).text(),
                                textPart.payload(),
                                sanitizeStringMap(textPart.attributes(), session))
                        : part)
                .toList();
        return new ToolResultPart(
                result.id(),
                result.name(),
                content,
                result.isError(),
                result.payload(),
                sanitizeStringMap(result.attributes(), session));
    }

    private Map<String, Object> sanitizeMap(Map<String, ?> values, PiiRedactor.Session session) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> safe = new LinkedHashMap<>();
        values.forEach((key, value) -> safe.put(
                session.redact(key).text(),
                sanitizeValue(value, session)));
        return safe;
    }

    private Map<String, String> sanitizeStringMap(
            Map<String, String> values,
            PiiRedactor.Session session) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        Map<String, String> safe = new LinkedHashMap<>();
        values.forEach((key, value) -> safe.put(
                session.redact(key).text(),
                session.redact(value).text()));
        return safe;
    }

    private Object sanitizeValue(Object value, PiiRedactor.Session session) {
        if (value instanceof String text) {
            return session.redact(text).text();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> safe = new LinkedHashMap<>();
            map.forEach((key, nested) -> safe.put(
                    session.redact(String.valueOf(key)).text(),
                    sanitizeValue(nested, session)));
            return safe;
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream()
                    .map(item -> sanitizeValue(item, session))
                    .toList();
        }
        return value;
    }

    private ChatResponse restoreAssistantText(ChatResponse response, PiiRedactor.Session session) {
        if (response == null || response.getResults() == null || response.getResults().isEmpty()) {
            return response;
        }
        List<Generation> restored = response.getResults().stream()
                .map(generation -> {
                    AssistantMessage output = generation.getOutput();
                    String text = session.restore(output.getText());
                    if (Objects.equals(text, output.getText())) {
                        return generation;
                    }
                    return new Generation(output.mutate().content(text).build(), generation.getMetadata());
                })
                .toList();
        return ChatResponse.builder().from(response).generations(restored).build();
    }

    private static final class StreamingRestorer {

        private final PiiRedactor.Session session;
        private final List<String> tokens;
        private final List<StringBuilder> pendingByGeneration = new ArrayList<>();

        private StreamingRestorer(PiiRedactor.Session session) {
            this.session = session;
            this.tokens = session.placeholderTokens().stream().toList();
        }

        private ChatResponse restore(ChatResponse response) {
            List<Generation> generations = new ArrayList<>();
            for (int index = 0; index < response.getResults().size(); index++) {
                Generation generation = response.getResults().get(index);
                while (pendingByGeneration.size() <= index) {
                    pendingByGeneration.add(new StringBuilder());
                }
                String chunk = generation.getOutput().getText();
                String restoredChunk = safeChunk(index, chunk == null ? "" : chunk);
                AssistantMessage output = generation.getOutput().mutate()
                        .content(restoredChunk)
                        .build();
                generations.add(new Generation(output, generation.getMetadata()));
            }
            return ChatResponse.builder().from(response).generations(generations).build();
        }

        private String safeChunk(int index, String chunk) {
            StringBuilder pending = pendingByGeneration.get(index);
            pending.append(chunk);
            int emitLength = pending.length();
            String current = pending.toString();
            for (String token : tokens) {
                int maximumPrefix = Math.min(token.length() - 1, current.length());
                for (int prefixLength = 1; prefixLength <= maximumPrefix; prefixLength++) {
                    if (current.endsWith(token.substring(0, prefixLength))) {
                        emitLength = Math.min(emitLength, current.length() - prefixLength);
                    }
                }
            }
            String emit = current.substring(0, emitLength);
            pending.setLength(0);
            pending.append(current.substring(emitLength));
            return session.restore(emit);
        }

        private List<ChatResponse> flush() {
            List<ChatResponse> flushed = new ArrayList<>();
            for (StringBuilder pending : pendingByGeneration) {
                if (!pending.isEmpty()) {
                    String text = session.restore(pending.toString());
                    flushed.add(new ChatResponse(List.of(
                            new Generation(new AssistantMessage(text)))));
                    pending.setLength(0);
                }
            }
            return flushed;
        }
    }
}
