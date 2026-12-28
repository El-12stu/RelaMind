package io.el12stu.RelaMind.agent;

import io.el12stu.RelaMind.advisor.MyLoggerAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * AI 超级智能体（设置为原型，确保每次注入都是一个新的、干净的实例）
 */
@Component
@Scope("prototype")
public class Manus extends ToolCallAgent {

    public Manus(
            ToolCallback[] allTools,
            ChatModel chatModel,
            @Value("${spring.ai.openai.base-url:}") String openAiBaseUrl) {
        super(allTools, chatModel, openAiBaseUrl);
        this.setName("Manus");

        // ✅ 精简的系统提示词（每次think都会发送，需要尽量简短）
        String SYSTEM_PROMPT = """
                You are Manus, a task-oriented AI assistant. Complete tasks efficiently, then STOP.
                
                CRITICAL: doTerminate() is your ONLY way to end tasks. Call it when:
                - All task parts completed + output generated in requested format, OR
                - Unable to proceed further
                
                Output format: Match user's request (PDF→generatePDF, file→writeFile, text→writeFile)
                Efficiency: Search before scrape, read before write, collect all info before generating output.
                Download only resources needed for final output.
                
                Before doTerminate: Verify task understood + info collected + output generated + all parts done.
                """;

        this.setSystemPrompt(SYSTEM_PROMPT);

        // ✅ 精简的下一步提示词（每次think都会发送，需要尽量简短）
        String NEXT_STEP_PROMPT = """
                Decide next action:
                1. Review conversation history - what's done? what's missing? what format needed?
                2. Choose the SINGLE most important next task and appropriate tool
                3. If complete: generate output in requested format → call doTerminate()
                   If stuck: generate partial output → call doTerminate()
                   Otherwise: use appropriate tool
                4. Don't repeat calls, combine info before output, match user's format.
                """;

        this.setNextStepPrompt(NEXT_STEP_PROMPT);

        // 增加步数以应对复杂任务
        this.setMaxSteps(10);

        // 初始化 AI 对话客户端
        ChatClient.Builder builder = ChatClient.builder(chatModel)
                .defaultAdvisors(new MyLoggerAdvisor());

        // 注意：不在这里设置 defaultToolCallbacks，避免与 ToolCallAgent.think() 中的 toolCallbacks 重复注册
        // 工具会在每次 think() 调用时通过 toolCallbacks(availableTools) 注册

        ChatClient chatClient = builder.build();
        this.setChatClient(chatClient);
    }
}
