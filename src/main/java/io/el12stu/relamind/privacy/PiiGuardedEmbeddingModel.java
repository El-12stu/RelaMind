package io.el12stu.relamind.privacy;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Masks text before it reaches a provider-backed embedding implementation.
 */
final class PiiGuardedEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final PiiRedactor redactor;

    PiiGuardedEmbeddingModel(EmbeddingModel delegate, PiiRedactor redactor) {
        this.delegate = delegate;
        this.redactor = redactor;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        PiiRedactor.Session session = redactor.newSession();
        List<String> safeInstructions = request.getInstructions().stream()
                .map(instruction -> session.redact(instruction).text())
                .toList();
        return delegate.call(new EmbeddingRequest(safeInstructions, request.getOptions()));
    }

    @Override
    public float[] embed(Document document) {
        return delegate.embed(sanitize(document));
    }

    @Override
    public String getEmbeddingContent(Document document) {
        return redactor.redact(delegate.getEmbeddingContent(document)).text();
    }

    @Override
    public int dimensions() {
        return delegate.dimensions();
    }

    private Document sanitize(Document document) {
        return document.mutate()
                .text(redactor.redact(document.getText()).text())
                .metadata(sanitizeMetadata(document.getMetadata()))
                .build();
    }

    private Map<String, Object> sanitizeMetadata(Map<String, Object> metadata) {
        Map<String, Object> safe = new LinkedHashMap<>();
        metadata.forEach((key, value) -> safe.put(
                redactor.redact(key).text(),
                sanitizeValue(value)));
        return safe;
    }

    private Object sanitizeValue(Object value) {
        if (value instanceof String text) {
            return redactor.redact(text).text();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> safe = new LinkedHashMap<>();
            map.forEach((key, nested) -> safe.put(
                    redactor.redact(String.valueOf(key)).text(),
                    sanitizeValue(nested)));
            return safe;
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(this::sanitizeValue).toList();
        }
        return value;
    }
}
