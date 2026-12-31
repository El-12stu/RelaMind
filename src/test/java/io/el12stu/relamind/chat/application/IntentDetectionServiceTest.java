package io.el12stu.relamind.chat.application;

import io.el12stu.relamind.chat.application.IntentDetectionResult.ChatIntent;
import org.junit.jupiter.api.Test;
import org.springframework.ai.decision.DecisionModel;
import org.springframework.ai.decision.DecisionPrompt;
import org.springframework.ai.decision.DecisionResponse;
import org.springframework.ai.decision.answer.ChoiceAnswer;
import org.springframework.ai.decision.question.ChoiceQuestion;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntentDetectionServiceTest {

    @Test
    void acceptsHighConfidenceDiaryRetrieval() {
        IntentDetectionService service = serviceReturning(ChatIntent.RAG_QUERY, 0.9);

        IntentDetectionResult result = service.detectIntent("回顾一下我过去写的日记");

        assertEquals(ChatIntent.RAG_QUERY, result.intent());
        assertEquals(0.9, result.confidence());
    }

    @Test
    void ambiguousDiaryRelatedMessageDoesNotForceRetrieval() {
        IntentDetectionService service = serviceReturning(ChatIntent.NORMAL_CHAT, 0.8);

        IntentDetectionResult result = service.detectIntent("我今天想在日记里写点什么，也有点难过");

        assertEquals(ChatIntent.NORMAL_CHAT, result.intent());
    }

    @Test
    void lowConfidenceRetrievalFallsBackToNormalChatWithoutPromptingTheUser() {
        IntentDetectionService service = serviceReturning(ChatIntent.RAG_QUERY, 0.71);

        IntentDetectionResult result = service.detectIntent("我最近感觉不太对");

        assertEquals(ChatIntent.NORMAL_CHAT, result.intent());
        assertEquals(0.71, result.confidence());
        assertFalse(result.reason().isBlank());
    }

    @Test
    void toolRouteUsesHigherConfidenceGate() {
        IntentDetectionService belowGate = serviceReturning(ChatIntent.TOOL_CALL, 0.87);
        IntentDetectionService aboveGate = serviceReturning(ChatIntent.TOOL_CALL, 0.89);

        assertEquals(ChatIntent.NORMAL_CHAT, belowGate.detectIntent("帮我搜索这个网址").intent());
        assertEquals(ChatIntent.TOOL_CALL, aboveGate.detectIntent("帮我搜索这个网址").intent());
    }

    @Test
    void missingOrFailingDecisionModelFallsBackToNormalChat() {
        IntentDetectionService missing = new IntentDetectionService(Optional.empty(), 0.72, 0.88);
        IntentDetectionService failing = new IntentDetectionService(
                Optional.of(prompt -> {
                    throw new IllegalStateException("offline");
                }),
                0.72,
                0.88);

        assertEquals(ChatIntent.NORMAL_CHAT, missing.detectIntent("查一下我以前写过什么").intent());
        assertEquals(ChatIntent.NORMAL_CHAT, failing.detectIntent("帮我下载文件").intent());
    }

    @Test
    void emptyMessageDoesNotCallModel() {
        AtomicInteger calls = new AtomicInteger();
        DecisionModel model = prompt -> {
            calls.incrementAndGet();
            return response(prompt, ChatIntent.TOOL_CALL.name(), 1.0);
        };
        IntentDetectionService service = new IntentDetectionService(Optional.of(model), 0.72, 0.88);

        assertEquals(ChatIntent.NORMAL_CHAT, service.detectIntent("  ").intent());
        assertEquals(0, calls.get());
    }

    @Test
    void decisionPromptPassesUserTextAsDataAndDefinesThreeRoutes() {
        AtomicInteger calls = new AtomicInteger();
        DecisionModel model = prompt -> {
            calls.incrementAndGet();
            assertTrue(prompt.getInstructions().toString().contains("user_message"));
            assertTrue(prompt.getQuestions().get("intent") instanceof ChoiceQuestion);
            assertEquals(3, ((ChoiceQuestion) prompt.getQuestions().get("intent")).getOptions().size());
            return response(prompt, ChatIntent.NORMAL_CHAT.name(), 0.9);
        };
        IntentDetectionService service = new IntentDetectionService(Optional.of(model), 0.72, 0.88);

        service.detectIntent("帮我搜一下，但这是我在描述今天的心情");

        assertEquals(1, calls.get());
    }

    @Test
    void rejectsInvalidConfidenceThresholds() {
        assertThrows(IllegalArgumentException.class,
                () -> new IntentDetectionService(Optional.empty(), -0.01, 0.88));
        assertThrows(IllegalArgumentException.class,
                () -> new IntentDetectionService(Optional.empty(), 0.72, 1.01));
    }

    private IntentDetectionService serviceReturning(ChatIntent intent, double confidence) {
        DecisionModel model = prompt -> response(prompt, intent.name(), confidence);
        return new IntentDetectionService(Optional.of(model), 0.72, 0.88);
    }

    private static DecisionResponse response(DecisionPrompt prompt, String intent, double confidence) {
        return DecisionResponse.builder(prompt)
                .answer("intent", ChoiceAnswer.builder()
                        .value(intent)
                        .probabilities(Map.of(intent, confidence))
                        .build())
                .build();
    }
}
