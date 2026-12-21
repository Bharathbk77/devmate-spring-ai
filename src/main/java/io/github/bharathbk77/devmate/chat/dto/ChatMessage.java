package io.github.bharathbk77.devmate.chat.dto;

/**
 * One stored message of a conversation.
 *
 * @param role who wrote it: "user" or "assistant"
 * @param text message text
 */
public record ChatMessage(String role, String text) {
}
