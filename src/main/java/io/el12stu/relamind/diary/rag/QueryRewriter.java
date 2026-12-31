package io.el12stu.relamind.diary.rag;

import io.el12stu.relamind.privacy.PiiRedactor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.stereotype.Component;

/**
 * 查询重写器
 */
@Component
public class QueryRewriter {

    private final QueryTransformer queryTransformer;
    private final PiiRedactor piiRedactor;

    public QueryRewriter(ChatModel dashscopeChatModel, PiiRedactor piiRedactor) {
        this.piiRedactor = piiRedactor;
        ChatClient.Builder builder = ChatClient.builder(dashscopeChatModel);
        // 创建查询重写转换器
        queryTransformer = RewriteQueryTransformer.builder()
                .chatClientBuilder(builder)
                .build();
    }

    /**
     * 执行查询重写
     *
     * @param prompt
     * @return
     */
    public String doQueryRewrite(String prompt) {
        PiiRedactor.Session session = piiRedactor.newSession();
        String safePrompt = session.redact(prompt).text();
        Query query = new Query(safePrompt);
        // 执行查询重写
        Query transformedQuery = queryTransformer.transform(query);
        // 输出重写后的查询
        return session.restore(transformedQuery.text());
    }
}
