package io.el12stu.relamind.chat.session;

import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Maps browser conversation identifiers to server-owned Spring AI sessions.
 *
 * The configured owner is a single-user deployment boundary, not authentication.
 */
@Component
public class SessionChatContext {

    private final SessionService sessionService;
    private final String ownerId;

    public SessionChatContext(
            SessionService sessionService,
            @Value("${relamind.session.owner-id:local-owner}") String ownerId) {
        this.sessionService = sessionService;
        this.ownerId = ownerId;
    }

    public String resolveSessionId(String clientChatId) {
        String locator = clientChatId == null || clientChatId.isBlank()
                ? UUID.randomUUID().toString()
                : clientChatId.trim();
        if (locator.length() > 256) {
            throw new IllegalArgumentException("chatId must not exceed 256 characters");
        }

        String sessionId = UUID.nameUUIDFromBytes(
                (ownerId + "\u0000" + locator).getBytes(StandardCharsets.UTF_8)).toString();
        Session session = sessionService.findOrCreate(CreateSessionRequest.builder()
                .id(sessionId)
                .metadata(SessionAttributes.PRINCIPAL_NAME, ownerId)
                .build());
        String sessionOwner = SessionAttributes.principalName(session);
        if (!ownerId.equals(sessionOwner)) {
            throw new IllegalStateException("Session owner does not match configured owner");
        }
        return session.id();
    }

    public String ownerId() {
        return ownerId;
    }
}
