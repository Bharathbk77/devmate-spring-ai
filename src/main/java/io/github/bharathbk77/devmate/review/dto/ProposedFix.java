package io.github.bharathbk77.devmate.review.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** Reply of the fixer agent. */
public record ProposedFix(@JsonPropertyDescription("The complete corrected code, without Markdown") String code,
		@JsonPropertyDescription("What was changed and why, in a few sentences") String explanation) {
}
