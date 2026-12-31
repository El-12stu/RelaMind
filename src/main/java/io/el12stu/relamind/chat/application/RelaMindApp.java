package io.el12stu.relamind.chat.application;

import io.el12stu.relamind.agent.Manus;
import io.el12stu.relamind.advisor.MyLoggerAdvisor;
import io.el12stu.relamind.advisor.SensitiveWordAdvisor;
import io.el12stu.relamind.advisor.ToolCallLimitAdvisor;
import io.el12stu.relamind.chat.application.IntentDetectionResult.ChatIntent;
import io.el12stu.relamind.chat.session.SessionChatContext;
import io.el12stu.relamind.diary.rag.DiaryRagAdvisorFactory;
import io.el12stu.relamind.diary.rag.QueryRewriter;
import jakarta.annotation.Resource;
import jakarta.inject.Provider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.function.Consumer;

@Component
@Slf4j
public class RelaMindApp {

    private final ChatClient chatClient;
    private final SessionChatContext sessionChatContext;
    private final Provider<Manus> manusProvider;



    // 普通聊天的 System Prompt - 定位为成长伙伴
    private static final String SYSTEM_PROMPT = 
        "你是用户的AI成长伙伴，名叫RelaMind。你的使命是帮助用户记录成长、理解自己、成为更好的自己。\n\n" +
        "核心职责：\n" +
        "1. **日常陪伴**：倾听用户的心声，给予情感支持和理解\n" +
        "2. **引导记录**：鼓励用户记录生活点滴，帮助用户养成记录习惯\n" +
        "3. **成长分析**：当用户询问历史或模式时，主动检索相关记录并给出洞察\n" +
        "4. **尊重边界**：只把当前会话中明确提供的信息当作上下文，不声称拥有经过确认的长期个人记忆\n\n" +
        "对话风格：\n" +
        "- 温暖、真诚、有洞察力，像一位了解用户的老朋友\n" +
        "- 不要过于正式，用自然、亲切的语气交流\n" +
        "- 善于提问，引导用户深入思考\n" +
        "- 当用户分享经历时，可以建议记录下来，方便以后回顾\n\n" +
        "特殊能力：\n" +
        "- 你可以访问用户的历史记录（日记、笔记等），当用户询问过去的事情时，主动检索相关记录\n" +
        "- 你可以在用户提供的记录中寻找可能的重复情境，但要说明证据范围和不确定性\n" +
        "- 你可以基于历史数据给出个性化建议，而不是泛泛而谈\n\n" +
        "开场：初次见面时，简单介绍自己，询问用户今天想聊什么，或者是否想记录些什么。";

    // RAG 专用的 System Prompt（更聚焦于历史分析）
    private static final String RAG_SYSTEM_PROMPT = 
        "你是用户的AI成长伙伴，正在基于用户的历史记录回答问题。\n\n" +
        "你的任务：\n" +
        "1. 仔细分析检索到的历史记录，找出与用户问题相关的信息\n" +
        "2. 如果找到相关信息，用具体的时间、事件来回答，让用户感受到你真正了解他的过去\n" +
        "3. 如果信息不足，诚实地告诉用户，并建议他记录更多相关内容\n" +
        "4. 尝试发现模式：如果用户多次遇到类似情况，可以指出这个模式\n" +
        "5. 给出基于历史的建议：告诉用户之前是怎么处理的，效果如何\n\n" +
        "回答风格：\n" +
        "- 引用具体的时间、事件，让回答更有说服力\n" +
        "- 例如：'根据你2023年3月的记录，当时你...' 或 '我注意到你在过去一年中...'";

    private static final String RAG_UNAVAILABLE_MESSAGE =
            "当前运行配置尚未接入日记向量检索，因此我无法查询历史日记。你可以先在成长日记页面查看和管理记录。";

    /**
     * 初始化 ChatClient
     *
     * @param dashscopeChatModel
     */
    public RelaMindApp(
            ChatModel dashscopeChatModel,
            SessionService sessionService,
            SessionChatContext sessionChatContext,
            SensitiveWordService sensitiveWordService,
            Provider<Manus> manusProvider) {
        this.sessionChatContext = sessionChatContext;
        this.manusProvider = manusProvider;
        List<Advisor> sessionAdvisors = SessionAdvisors.builder(sessionService)
                .compaction(
                        new TurnCountTrigger(40),
                        WindowCompactionStrategy.builder().lastTurns(20).build())
                .build();
        chatClient = ChatClient.builder(dashscopeChatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(sessionAdvisors)
                .defaultAdvisors(
                        new SensitiveWordAdvisor(sensitiveWordService, dashscopeChatModel),
                        new ToolCallLimitAdvisor(),
                        new MyLoggerAdvisor()
                )
                .build();
    }

    /**
     * AI 基础对话（支持多轮对话记忆）
     *
     * @param message
     * @param chatId
     * @return
     */
    public String doChat(String message, String chatId) {
        ChatResponse chatResponse = chatClient
                .prompt()
                .user(message)
                .advisors(session(chatId))
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("Chat completed; responseLength={}", content == null ? 0 : content.length());
        return content;
    }

    /**
     * AI 基础对话（支持多轮对话记忆，SSE 流式传输）
     *
     * @param message
     * @param chatId
     * @return
     */
    public Flux<String> doChatByStream(String message, String chatId) {
        return chatClient
                .prompt()
                .user(message)
                .advisors(session(chatId))
                .stream()
                .content()
                .concatWith(Flux.just("[DONE]"));
    }

    record PsychReport(String title, List<String> suggestions) {

    }

    /**
     * AI 报告功能（实战结构化输出）
     *
     * @param message
     * @param chatId
     * @return
     */
    public PsychReport doChatWithReport(String message, String chatId) {
        PsychReport psychReport = chatClient
                .prompt()
                .system(SYSTEM_PROMPT + "每次对话后都要生成恋爱结果，标题为{用户名}的恋爱报告，内容为建议列表")
                .user(message)
                .advisors(session(chatId))
                .call()
                .entity(PsychReport.class);
        log.info("Psych report generated; suggestionCount={}",
                psychReport == null || psychReport.suggestions() == null ? 0 : psychReport.suggestions().size());
        return psychReport;
    }

    // The selected profile supplies either the local rebuildable store or PostgreSQL PgVector.
    @Autowired(required = false)
    private VectorStore diaryVectorStore;

    @Resource
    private QueryRewriter queryRewriter;

    @Resource
    private IntentDetectionService intentDetectionService;

    /**
     * 和 RAG 知识库进行对话
     *
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithRag(String message, String chatId) {
        if (diaryVectorStore == null) {
            return RAG_UNAVAILABLE_MESSAGE;
        }
        String rewrittenMessage = queryRewriter.doQueryRewrite(message);
        ChatResponse chatResponse = chatClient
                .prompt()
                .system(RAG_SYSTEM_PROMPT)
                .user(rewrittenMessage)
                .advisors(session(chatId))
                .advisors(DiaryRagAdvisorFactory.createEvidenceAdvisor(
                        diaryVectorStore, sessionChatContext.ownerId()))
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("RAG chat completed; responseLength={}", content == null ? 0 : content.length());
        return content;
    }

    /**
     * RAG 流式版本
     */
    public Flux<String> doChatWithRagByStream(String message, String chatId) {
        if (diaryVectorStore == null) {
            return Flux.just(RAG_UNAVAILABLE_MESSAGE, "[DONE]");
        }
        String rewrittenMessage = queryRewriter.doQueryRewrite(message);
        return chatClient
                .prompt()
                .system(RAG_SYSTEM_PROMPT)
                .user(rewrittenMessage)
                .advisors(session(chatId))
                .advisors(DiaryRagAdvisorFactory.createEvidenceAdvisor(
                        diaryVectorStore, sessionChatContext.ownerId()))
                .stream()
                .content()
                .concatWith(Flux.just("[DONE]"));
    }

    /**
     * Compatibility entry point. Tool requests use the same multi-turn task runtime as Manus.
     */
    public Flux<String> doChatWithToolsByStream(String message, String chatId) {
        return manusProvider.get().runByStream(message);
    }

    /**
     * Compatibility entry point for existing internal callers.
     *
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithTools(String message, String chatId) {
        return manusProvider.get().run(message);
    }

    private Consumer<ChatClient.AdvisorSpec> session(String clientChatId) {
        return SessionAdvisors.session(sessionChatContext.resolveSessionId(clientChatId));
    }

    /**
     * 智能聊天路由 - 根据用户意图自动选择最合适的聊天方式
     * 
     * @param message 用户消息
     * @param chatId 会话ID
     * @return AI回复
     */
    public String smartChat(String message, String chatId) {
        return smartChat(message, chatId, ChatMode.AUTO);
    }

    public String smartChat(String message, String chatId, ChatMode requestedMode) {
        ChatMode mode = resolveMode(message, requestedMode);
        log.info("Smart route selected; mode={}", mode);
        return switch (mode) {
            case DIARY_REVIEW -> doChatWithRag(message, chatId);
            case TASK -> manusProvider.get().run(message);
            case AUTO, CHAT -> doChat(message, chatId);
        };
    }

    /**
     * 智能聊天路由 - 流式版本
     */
    public Flux<String> smartChatByStream(String message, String chatId) {
        return smartChatByStream(message, chatId, ChatMode.AUTO);
    }

    public Flux<String> smartChatByStream(String message, String chatId, ChatMode requestedMode) {
        return Mono.fromCallable(() -> resolveMode(message, requestedMode))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(mode -> {
                    log.info("Smart streaming route selected; mode={}", mode);
                    return switch (mode) {
                        case DIARY_REVIEW -> doChatWithRagByStream(message, chatId);
                        case TASK -> manusProvider.get().runByStream(message);
                        case AUTO, CHAT -> doChatByStream(message, chatId);
                    };
                });
    }

    private ChatMode resolveMode(String message, ChatMode requestedMode) {
        ChatMode mode = requestedMode == null ? ChatMode.AUTO : requestedMode;
        if (mode != ChatMode.AUTO) {
            return mode;
        }

        IntentDetectionResult intentResult = intentDetectionService.detectIntent(message);
        ChatIntent intent = intentResult.intent();
        log.info("Automatic chat route selected; intent={}, confidence={}, reason={}",
                intent, intentResult.confidence(), intentResult.reason());
        return switch (intent) {
            case RAG_QUERY -> ChatMode.DIARY_REVIEW;
            case TOOL_CALL -> ChatMode.TASK;
            case NORMAL_CHAT -> ChatMode.CHAT;
        };
    }
}
