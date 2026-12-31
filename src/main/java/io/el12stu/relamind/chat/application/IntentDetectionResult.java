package io.el12stu.relamind.chat.application;

/**
 * Internal routing decision for a chat request.
 */
public record IntentDetectionResult(ChatIntent intent, double confidence, String reason) {

    public enum ChatIntent {
        NORMAL_CHAT,
        RAG_QUERY,
        TOOL_CALL
    }
}
