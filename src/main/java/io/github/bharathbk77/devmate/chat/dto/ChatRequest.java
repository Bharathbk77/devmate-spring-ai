package io.github.bharathbk77.devmate.chat.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for chat endpoints.
 *
 * @param conversationId random id chosen by the client; the same id continues the same conversation
 * @param message the user prompt sent to the AI model
 */
public record ChatRequest(
		@NotNull(message = "Conversation id is required") UUID conversationId,
		@NotBlank(message = "Message must not be blank") @Size(max = 8000, message = "Message must not exceed 8000 characters") String message) {
}
