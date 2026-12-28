package io.github.bharathbk77.devmate.review.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import io.github.bharathbk77.devmate.ticket.dto.Severity;

/** One problem found by a reviewer. */
public record Finding(@JsonPropertyDescription("Severity according to the guide") Severity severity,
		@JsonPropertyDescription("Short title, at most 10 words") String title,
		@JsonPropertyDescription("What is wrong and when it causes harm, in one or two sentences") String problem) {
}
