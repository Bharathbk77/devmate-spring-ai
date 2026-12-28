package io.github.bharathbk77.devmate.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for a code review.
 *
 * @param code the code to review. The limit keeps it and its fix inside a small model's context.
 */
public record CodeReviewRequest(
		@NotBlank(message = "Code must not be blank") @Size(max = 8000, message = "Code must not exceed 8000 characters") String code) {
}
