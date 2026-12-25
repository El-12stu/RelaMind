package io.el12stu.RelaMind.rag;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class RelaMindAppDocumentLoaderTest {

    @Test
    void loadMarkdowns() {
        RelaMindAppDocumentLoader loader = new RelaMindAppDocumentLoader(
                new PathMatchingResourcePatternResolver());

        var documents = loader.loadMarkdowns();

        Assertions.assertFalse(documents.isEmpty());
        Assertions.assertTrue(documents.stream()
                .allMatch(document -> document.getMetadata().containsKey("filename")));
    }
}
