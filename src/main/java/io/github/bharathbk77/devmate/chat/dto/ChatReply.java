package io.github.bharathbk77.devmate.chat.dto;

/**
 * Response payload containing the AI model's generated text or stream chunk.
 *
 * @param content generated text content
 */
public record ChatReply(String content) {
}

