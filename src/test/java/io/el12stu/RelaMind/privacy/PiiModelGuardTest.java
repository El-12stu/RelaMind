package io.el12stu.RelaMind.privacy;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PiiModelGuardTest {

    @Test
    void masksAllChatMessageTypesBeforeCallAndRestoresOnlyAssistantTextLocally() {
        ChatModel delegate = mock(ChatModel.class);
        PiiGuardedChatModel guarded = new PiiGuardedChatModel(delegate, context("张三"));
        AtomicReference<String> personToken = new AtomicReference<>();
        AtomicReference<String> mobileToken = new AtomicReference<>();
        Prompt prompt = new Prompt(List.of(
                new SystemMessage("分析姓名：张三。"),
                UserMessage.builder()
                        .text("手机号 13800138000")
                        .metadata(Map.of("contact", "13800138000"))
                        .build(),
                AssistantMessage.builder()
                        .content("之前提到 13800138000")
                        .toolCalls(List.of(new AssistantMessage.ToolCall(
                                "call-1", "function", "lookup",
                                "{\"phone\":\"13800138000\"}")))
                        .build(),
                ToolResponseMessage.builder()
                        .responses(List.of(new ToolResponseMessage.ToolResponse(
                                "call-1", "lookup", "张三的号码是 13800138000")))
                        .build()));
        when(delegate.call(any(Prompt.class))).thenAnswer(invocation -> {
            Prompt sent = invocation.getArgument(0);
            String allText = sent.getInstructions().toString();
            assertFalse(allText.contains("13800138000"));
            assertFalse(allText.contains("张三"));
            UserMessage safeUserMessage = (UserMessage) sent.getInstructions().get(1);
            assertFalse(safeUserMessage.getMetadata().toString().contains("13800138000"));
            personToken.set(tokenFor(allText, "PERSON"));
            mobileToken.set(tokenFor(allText, "MOBILE"));
            assertTrue(personToken.get() != null);
            assertTrue(mobileToken.get() != null);
            return response("你提到的 " + personToken.get() + "，号码是 " + mobileToken.get() + "。");
        });

        ChatResponse response = guarded.call(prompt);

        assertEquals("你提到的 张三，号码是 13800138000。",
                response.getResult().getOutput().getText());
        verify(delegate).call(any(Prompt.class));
    }

    @Test
    void restoresPlaceholdersSplitAcrossStreamingChunks() {
        ChatModel delegate = mock(ChatModel.class);
        PiiGuardedChatModel guarded = new PiiGuardedChatModel(delegate, context(""));
        when(delegate.stream(any(Prompt.class))).thenAnswer(invocation -> {
            String sent = invocation.<Prompt>getArgument(0).getContents();
            String mobileToken = tokenFor(sent, "MOBILE");
            assertTrue(mobileToken != null);
            int splitAt = mobileToken.length() / 2;
            return Flux.just(
                    response("你的手机号是 " + mobileToken.substring(0, splitAt)),
                    response(mobileToken.substring(splitAt) + "。"));
        });

        List<String> chunks = guarded.stream(new Prompt(new UserMessage("13800138000")))
                .map(item -> item.getResult().getOutput().getText())
                .collectList()
                .block();

        assertEquals("你的手机号是 13800138000。", String.join("", chunks));
    }

    @Test
    void sharesOnePlaceholderMappingAcrossModelCallsWithinATaskScope() {
        PiiRedactionContext context = context("");
        ChatModel delegate = mock(ChatModel.class);
        PiiGuardedChatModel guarded = new PiiGuardedChatModel(delegate, context);
        AtomicReference<String> firstSent = new AtomicReference<>();
        AtomicReference<String> secondSent = new AtomicReference<>();
        when(delegate.call(any(Prompt.class))).thenAnswer(invocation -> {
            String sent = invocation.<Prompt>getArgument(0).getContents();
            if (firstSent.get() == null) {
                firstSent.set(sent);
            } else {
                secondSent.set(sent);
            }
            return response("Done.");
        });

        try (PiiRedactionContext.Scope ignored = context.open()) {
            guarded.call(new Prompt("User phone: 13800138000"));
            guarded.call(new Prompt("Check this phone: 13800138000"));
        }

        assertEquals(tokenFor(firstSent.get(), "MOBILE"), tokenFor(secondSent.get(), "MOBILE"));
        assertTrue(firstSent.get().contains("User phone:"));
        assertTrue(secondSent.get().contains("Check this phone:"));
        assertFalse(firstSent.get().contains("13800138000"));
        assertFalse(secondSent.get().contains("13800138000"));
    }

    @Test
    void masksEmbeddingRequestsAndDocuments() {
        EmbeddingModel delegate = mock(EmbeddingModel.class);
        PiiGuardedEmbeddingModel guarded = new PiiGuardedEmbeddingModel(delegate, new PiiRedactor(""));
        EmbeddingResponse response = mock(EmbeddingResponse.class);
        when(delegate.call(any(EmbeddingRequest.class))).thenReturn(response);
        when(delegate.embed(any(Document.class))).thenReturn(new float[]{0.1f});

        guarded.call(new EmbeddingRequest(List.of("联系 13800138000"), null));
        guarded.embed(new Document(
                "entry",
                "联系 13800138000",
                Map.of("owner", "13800138000", "nested", List.of("13800138000"))));

        var requestCaptor = org.mockito.ArgumentCaptor.forClass(EmbeddingRequest.class);
        verify(delegate).call(requestCaptor.capture());
        assertFalse(requestCaptor.getValue().getInstructions().getFirst().contains("13800138000"));
        var documentCaptor = org.mockito.ArgumentCaptor.forClass(Document.class);
        verify(delegate).embed(documentCaptor.capture());
        assertFalse(documentCaptor.getValue().getText().contains("13800138000"));
        assertFalse(documentCaptor.getValue().getMetadata().toString().contains("13800138000"));
    }

    @Test
    void postProcessorWrapsEverySpringManagedChatAndEmbeddingModel() {
        PiiModelGuardPostProcessor postProcessor =
                new PiiModelGuardPostProcessor(
                        () -> context(""),
                        () -> new PiiRedactor(""));

        assertInstanceOf(PiiGuardedChatModel.class,
                postProcessor.postProcessAfterInitialization(mock(ChatModel.class), "chatModel"));
        assertInstanceOf(PiiGuardedEmbeddingModel.class,
                postProcessor.postProcessAfterInitialization(
                        mock(EmbeddingModel.class), "embeddingModel"));
    }

    @Test
    void springRegistersTheGuardAroundProviderBeans() {
        new ApplicationContextRunner()
                .withUserConfiguration(GuardConfiguration.class)
                .run(context -> {
                    assertInstanceOf(PiiGuardedChatModel.class, context.getBean(ChatModel.class));
                    assertInstanceOf(
                            PiiGuardedEmbeddingModel.class,
                            context.getBean(EmbeddingModel.class));
                });
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }

    private static String tokenFor(String text, String category) {
        Matcher matcher = Pattern.compile(
                        "\\[\\[RM_PII_[0-9a-f-]+_" + Pattern.quote(category) + "_[0-9]+]]")
                .matcher(text);
        return matcher.find() ? matcher.group() : null;
    }

    private static PiiRedactionContext context(String knownNames) {
        return new PiiRedactionContext(new PiiRedactor(knownNames));
    }

    @Configuration(proxyBeanMethods = false)
    @Import({PiiEgressConfiguration.class, PiiRedactionContext.class})
    static class GuardConfiguration {

        @Bean
        ChatModel chatModel() {
            return mock(ChatModel.class);
        }

        @Bean
        EmbeddingModel embeddingModel() {
            return mock(EmbeddingModel.class);
        }
    }
}
