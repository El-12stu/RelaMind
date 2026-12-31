package io.el12stu.relamind.spike;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(
        classes = DashScopeProviderWiringTest.TestApplication.class,
        properties = {
                "spring.ai.dashscope.api-key=spike-dummy-key",
                "spring.datasource.url=jdbc:h2:mem:dashscope_spike"
        })
class DashScopeProviderWiringTest {

    @org.springframework.beans.factory.annotation.Autowired
    private ChatModel chatModel;

    @Test
    void createsDashScopeChatModelWithoutCallingExternalService() {
        assertNotNull(chatModel);
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestApplication {
    }
}
