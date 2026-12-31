package io.el12stu.relamind.spike;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class JdbcSessionPersistenceTest {

    @Test
    void restoresTypedMessageHistoryAfterRecreatingService() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:relamind_session;DB_CLOSE_DELAY=-1", "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource(
                "org/springframework/ai/session/jdbc/schema-h2.sql")).execute(dataSource);

        SessionService writer = sessionService(dataSource);
        var session = writer.findOrCreate(CreateSessionRequest.builder()
                .id("session-1")
                .metadata("ownerId", "local-user")
                .build());
        writer.appendMessage(session.id(), new UserMessage("我上周完成了论文初稿"));
        writer.appendMessage(session.id(), AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(
                        "call-1", "function", "saveReflection", "{\"topic\":\"论文初稿\"}")))
                .build());
        writer.appendMessage(session.id(), ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse(
                        "call-1", "saveReflection", "{\"saved\":true}")))
                .build());
        writer.appendMessage(session.id(), new AssistantMessage("这件进展已经记下。"));

        SessionService reader = sessionService(dataSource);
        var restored = reader.findById(session.id());

        assertNotNull(restored);
        assertEquals("local-user", restored.metadata().get("ownerId"));
        var messages = reader.getMessages(session.id());
        assertEquals(4, messages.size());
        assertEquals("我上周完成了论文初稿", messages.get(0).getText());
        assertEquals("call-1", ((AssistantMessage) messages.get(1)).getToolCalls().get(0).id());
        assertEquals("call-1", ((ToolResponseMessage) messages.get(2)).getResponses().get(0).id());
        assertEquals("这件进展已经记下。", messages.get(3).getText());
    }

    private SessionService sessionService(DriverManagerDataSource dataSource) {
        return DefaultSessionService.builder()
                .sessionRepository(JdbcSessionRepository.builder().dataSource(dataSource).build())
                .build();
    }
}
