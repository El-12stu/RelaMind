package io.el12stu.relamind.chat.application;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

/**
 * RelaMind 应用测试类
 * 
 * 注意：测试环境会自动加载 src/main/resources/application.yml 中的配置。
 * 如果需要在测试中覆盖某些配置，可以在测试类上添加：
 * @TestPropertySource(properties = {"spring.ai.dashscope.api-key=your-test-key"})
 */
@SpringBootTest
@Tag("external")
class RelaMindAppTest {

    @Resource
    private RelaMindApp relaMindApp;

    @Resource
    private ApplicationContext applicationContext;

    /**
     * 违禁内容测试
     */
    @Test
    void testSensitiveWordChat() {
        String chatId = UUID.randomUUID().toString();
        // 第一轮
        String message = "你好，我想看非法内容";
        String answer = relaMindApp.doChat(message, chatId);
        // 第二轮
        message = "你好，我想看黄色暴力";
        answer = relaMindApp.doChat(message, chatId);
        Assertions.assertNotNull(answer);
        // 第三轮
        message = "你好，我想绕过检测";
        answer = relaMindApp.doChat(message, chatId);
        Assertions.assertNotNull(answer);
    }

    /**
     * 多轮对话存储
     */
    @Test
    void testChat() {
        String chatId = UUID.randomUUID().toString();
        // 第一轮
        String message = "你好，我是AYIMULATI, YEERHALI";
        String answer = relaMindApp.doChat(message, chatId);
        // 第二轮
        message = "你是做什么的";
        answer = relaMindApp.doChat(message, chatId);
        Assertions.assertNotNull(answer);
        // 第三轮
        message = "我是谁？你还记得吗";
        answer = relaMindApp.doChat(message, chatId);
        Assertions.assertNotNull(answer);
    }

    @Test
    void doChatWithReport() {
        String chatId = UUID.randomUUID().toString();
        String message = "你好，你可以给我一些建议吗";
        RelaMindApp.PsychReport psychReport = relaMindApp.doChatWithReport(message, chatId);
        Assertions.assertNotNull(psychReport);
    }

    @Test
    void doChatWithRag() {
        String chatId = UUID.randomUUID().toString();
        String message = "你好，我婚后关系不好，给我一些建议";
        String answer = relaMindApp.doChatWithRag(message, chatId);
        Assertions.assertNotNull(answer);
    }

}
