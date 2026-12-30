package io.el12stu.RelaMind.privacy;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.config.BeanPostProcessor;

import java.util.function.Supplier;

/**
 * Wraps every Spring-managed chat and embedding provider at its model boundary.
 */
final class PiiModelGuardPostProcessor implements BeanPostProcessor {

    private final Supplier<PiiRedactionContext> redactionContext;
    private final Supplier<PiiRedactor> redactor;

    PiiModelGuardPostProcessor(
            Supplier<PiiRedactionContext> redactionContext,
            Supplier<PiiRedactor> redactor) {
        this.redactionContext = redactionContext;
        this.redactor = redactor;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof ChatModel chatModel && !(bean instanceof PiiGuardedChatModel)) {
            return new PiiGuardedChatModel(chatModel, redactionContext.get());
        }
        if (bean instanceof EmbeddingModel embeddingModel
                && !(bean instanceof PiiGuardedEmbeddingModel)) {
            return new PiiGuardedEmbeddingModel(embeddingModel, redactor.get());
        }
        return bean;
    }
}
