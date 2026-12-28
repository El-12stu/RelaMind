package io.el12stu.RelaMind.rag;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import java.util.Objects;

/**
 * 创建自定义的 RAG 检索增强顾问的工厂
 */
public class RelaMindAppRagCustomAdvisorFactory {
    private static final String DEFAULT_OWNER_ID = "local-owner";

    /**
     * 创建带有显式“无证据”响应的个人记录检索 Advisor。
     */
    public static Advisor createEvidenceAdvisor(VectorStore vectorStore) {
        return createEvidenceAdvisor(vectorStore, DEFAULT_OWNER_ID);
    }

    /**
     * 创建限制在指定所有者个人记录范围内的证据 Advisor。
     */
    public static Advisor createEvidenceAdvisor(VectorStore vectorStore, String ownerId) {
        DocumentRetriever documentRetriever = createDiaryDocumentRetriever(vectorStore, ownerId);
        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .queryAugmenter(RelaMindAppContextualQueryAugmenterFactory.createInstance())
                .build();
    }

    public static DocumentRetriever createDiaryDocumentRetriever(VectorStore vectorStore) {
        return createDiaryDocumentRetriever(vectorStore, DEFAULT_OWNER_ID);
    }

    public static DocumentRetriever createDiaryDocumentRetriever(VectorStore vectorStore, String ownerId) {
        Objects.requireNonNull(vectorStore, "vectorStore must not be null");
        if (ownerId == null || ownerId.isBlank()) {
            throw new IllegalArgumentException("ownerId must not be blank");
        }

        FilterExpressionBuilder filterBuilder = new FilterExpressionBuilder();
        Filter.Expression expression = filterBuilder
                .and(
                        filterBuilder.eq("type", "diary"),
                        filterBuilder.eq("ownerId", ownerId))
                .build();
        return VectorStoreDocumentRetriever.builder()
                .vectorStore(vectorStore)
                .similarityThreshold(0.5)
                .topK(5)
                .filterExpression(expression)
                .build();
    }

    /**
     * 创建自定义的 RAG 检索增强顾问
     *
     * @param vectorStore 向量存储
     * @param status      状态
     * @return 自定义的 RAG 检索增强顾问
     */
    public static Advisor createRelaMindAppRagCustomAdvisor(VectorStore vectorStore, String status) {
        // 过滤特定状态的文档
        Filter.Expression expression = new FilterExpressionBuilder()
                .eq("status", status)
                .build();
        // 创建文档检索器
        DocumentRetriever documentRetriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(vectorStore)
                .filterExpression(expression) // 过滤条件
                .similarityThreshold(0.5) // 相似度阈值
                .topK(3) // 返回文档数量
                .build();
        return RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .queryAugmenter(RelaMindAppContextualQueryAugmenterFactory.createInstance())
                .build();
    }
}
