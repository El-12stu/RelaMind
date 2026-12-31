package io.el12stu.relamind.privacy;

import org.springframework.stereotype.Component;

/**
 * Shares placeholder mappings across the synchronous model/tool steps of one task.
 */
@Component
public class PiiRedactionContext {

    private final PiiRedactor redactor;
    private final ThreadLocal<PiiRedactor.Session> currentSession = new ThreadLocal<>();

    public PiiRedactionContext(PiiRedactor redactor) {
        this.redactor = redactor;
    }

    public Scope open() {
        if (currentSession.get() != null) {
            return () -> {};
        }
        currentSession.set(redactor.newSession());
        return currentSession::remove;
    }

    public PiiRedactor.Session currentOrNewSession() {
        PiiRedactor.Session session = currentSession.get();
        return session == null ? redactor.newSession() : session;
    }

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
