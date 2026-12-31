package io.el12stu.relamind.diary.application;

import io.el12stu.relamind.diary.model.DiaryEntry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class SpringAiDiaryReflectionGeneratorTest {

    @Test
    void convertsStructuredSpringAiOutputAndIgnoresMalformedEvidenceIds() {
        UUID entryId = UUID.randomUUID();
        ChatModel chatModel = mock(ChatModel.class);
        doReturn(ChatOptions.builder().build()).when(chatModel).getOptions();
        String modelJson = """
                {
                  "observations": [
                    {
                      "text": "A walk appeared in this entry.",
                      "evidenceIds": ["%s", "not-a-uuid"]
                    }
                  ]
                }
                """.formatted(entryId);
        doReturn(new ChatResponse(List.of(new Generation(
                AssistantMessage.builder().content(modelJson).build()))))
                .when(chatModel).call(any(Prompt.class));

        var draft = new SpringAiDiaryReflectionGenerator(chatModel).generate(
                "What helped this week?",
                List.of(new DiaryEntry(
                        entryId,
                        Instant.now(),
                        Instant.now(),
                        "I took a walk.",
                        "calm",
                        List.of("health"))));

        assertEquals(1, draft.observations().size());
        assertEquals("A walk appeared in this entry.", draft.observations().getFirst().text());
        assertEquals(List.of(entryId), draft.observations().getFirst().evidenceIds());
    }
}
