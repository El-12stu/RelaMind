package io.el12stu.relamind.chat.session;

import org.junit.jupiter.api.Test;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.jdbc.JdbcSessionRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SessionChatContextTest {

    @Test
    void scopesBrowserConversationIdToConfiguredOwnerAndPersistsSession() {
        DataSource dataSource = dataSource("relamind_session_context");
        SessionChatContext firstContext = new SessionChatContext(
                sessionService(dataSource), "owner-a");

        String firstSessionId = firstContext.resolveSessionId("browser-chat-1");
        String repeatedSessionId = firstContext.resolveSessionId("browser-chat-1");
        String otherOwnerSessionId = new SessionChatContext(sessionService(dataSource), "owner-b")
                .resolveSessionId("browser-chat-1");

        assertEquals(firstSessionId, repeatedSessionId);
        assertNotEquals(firstSessionId, otherOwnerSessionId);
        assertEquals("owner-a",
                SessionAttributes.principalName(sessionService(dataSource).findById(firstSessionId)));
    }

    @Test
    void rejectsOversizedClientConversationId() {
        SessionChatContext context = new SessionChatContext(
                sessionService(dataSource("relamind_session_length")), "owner-a");

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> context.resolveSessionId("x".repeat(257)));
    }

    private DataSource dataSource(String databaseName) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + databaseName + ";DB_CLOSE_DELAY=-1", "sa", "");
        new ResourceDatabasePopulator(new ClassPathResource(
                "org/springframework/ai/session/jdbc/schema-h2.sql")).execute(dataSource);
        return dataSource;
    }

    private SessionService sessionService(DataSource dataSource) {
        return DefaultSessionService.builder()
                .sessionRepository(JdbcSessionRepository.builder().dataSource(dataSource).build())
                .build();
    }
}
