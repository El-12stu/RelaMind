package io.el12stu.RelaMind.rag;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RelaMindAppRagCustomAdvisorFactoryTest {

    @Test
    void personalHistoryRetrievalFiltersDiaryDocumentsForConfiguredOwner() {
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
        String ownerId = "owner-123";
        DocumentRetriever retriever = RelaMindAppRagCustomAdvisorFactory
                .createDiaryDocumentRetriever(vectorStore, ownerId);

        retriever.retrieve(new Query("过去的记录"));

        var requestCaptor = org.mockito.ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(requestCaptor.capture());
        SearchRequest request = requestCaptor.getValue();
        Assertions.assertTrue(request.hasFilterExpression());
        var filterBuilder = new FilterExpressionBuilder();
        var expectedFilter = filterBuilder.and(
                filterBuilder.eq("type", "diary"),
                filterBuilder.eq("ownerId", ownerId))
                .build();
        Assertions.assertEquals(expectedFilter, request.getFilterExpression());
    }

    @Test
    void personalHistoryRetrievalRejectsBlankOwner() {
        VectorStore vectorStore = mock(VectorStore.class);

        assertThrows(IllegalArgumentException.class, () ->
                RelaMindAppRagCustomAdvisorFactory.createDiaryDocumentRetriever(vectorStore, " "));
    }
}
