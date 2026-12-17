package io.github.bharathbk77.devmate.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for chat endpoints.
 *
 * @param message the user prompt sent to the AI model
 */
public record ChatRequest(
		@NotBlank(message = "Message must not be blank") @Size(max = 8000, message = "Message must not exceed 8000 characters") String message) {
}

