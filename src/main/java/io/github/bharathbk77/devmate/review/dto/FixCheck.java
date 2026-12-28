package io.github.bharathbk77.devmate.review.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** Reply of the checker agent. */
public record FixCheck(@JsonPropertyDescription("True only if the fix is complete and correct") boolean approved,
		@JsonPropertyDescription("What still has to change, or an empty text if approved") String feedback) {
}
