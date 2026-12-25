package io.el12stu.relamind.spike;

import org.junit.jupiter.api.Test;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.advisor.SessionAdvisors;

import static org.junit.jupiter.api.Assertions.assertFalse;

class SessionAdvisorConfigurationTest {

    @Test
    void buildsMemoryAndTurnAdvisorsFromSessionService() {
        var sessionService = DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build())
                .build();

        var advisors = SessionAdvisors.builder(sessionService).build();

        assertFalse(advisors.isEmpty());
    }
}
