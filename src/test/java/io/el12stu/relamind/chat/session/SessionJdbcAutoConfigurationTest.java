package io.el12stu.relamind.chat.session;

import org.junit.jupiter.api.Test;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionService;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(
        classes = SessionJdbcAutoConfigurationTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:relamind_session_autoconfig;DB_CLOSE_DELAY=-1",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.ai.session.repository.jdbc.initialize-schema=always",
                "spring.ai.session.repository.jdbc.platform=h2",
                "spring.ai.dashscope.api-key=test-key",
                "relamind.session.owner-id=owner-a"
        })
class SessionJdbcAutoConfigurationTest {

    @Autowired
    private SessionChatContext sessionChatContext;

    @Autowired
    private SessionService sessionService;

    @Test
    void autoconfiguredJdbcSessionServiceStoresOwnerScopedSessions() {
        String sessionId = sessionChatContext.resolveSessionId("chat-1");

        assertNotNull(sessionService.findById(sessionId));
        assertEquals("owner-a", SessionAttributes.principalName(sessionService.findById(sessionId)));
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(SessionChatContext.class)
    static class TestApplication {}
}
