package io.github.bharathbk77.devmate.ticket.dto;

import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Structured result of analysing a bug report. Spring AI turns this record into a JSON
 * schema, so the field names and descriptions are also instructions to the model.
 */
public record TicketAnalysis(@JsonPropertyDescription("Short title, at most 10 words") String title,
		@JsonPropertyDescription("Area of the system affected") Category category,
		@JsonPropertyDescription("Severity according to the guide") Severity severity,
		@JsonPropertyDescription("What is going wrong, in one or two sentences") String summary,
		@JsonPropertyDescription("Most likely cause, stated as a possibility") String possibleCause,
		@JsonPropertyDescription("Concrete next step to fix or investigate the bug") String suggestedFix,
		@JsonPropertyDescription("Details the reporter should still provide") List<String> missingInformation) {

	/** Rejects incomplete model output, so callers never receive missing fields. */
	public TicketAnalysis {
		Objects.requireNonNull(title, "title");
		Objects.requireNonNull(category, "category");
		Objects.requireNonNull(severity, "severity");
		Objects.requireNonNull(summary, "summary");
		Objects.requireNonNull(possibleCause, "possibleCause");
		Objects.requireNonNull(suggestedFix, "suggestedFix");
		missingInformation = missingInformation == null ? List.of() : List.copyOf(missingInformation);
	}

}
