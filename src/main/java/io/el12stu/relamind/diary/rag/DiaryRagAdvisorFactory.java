package io.el12stu.relamind.diary.rag;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.document.Document;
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
public class DiaryRagAdvisorFactory {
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
                .documentRetriever(query -> documentRetriever.retrieve(query).stream().map(document -> {
                    Object date = document.getMetadata().get("createdAt");
                    return date == null ? document : new Document(document.getId(),
                            "日记日期（UTC）：" + date + "\n" + document.getText(), document.getMetadata());
                }).toList())
                .queryAugmenter(DiaryRagQueryAugmenterFactory.createInstance())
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

}
