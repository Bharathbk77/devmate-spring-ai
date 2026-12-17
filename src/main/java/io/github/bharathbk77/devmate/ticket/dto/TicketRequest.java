package io.github.bharathbk77.devmate.ticket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for ticket analysis.
 *
 * @param report the bug report, which may include code or a stack trace
 */
public record TicketRequest(
		@NotBlank(message = "Report must not be blank") @Size(max = 20000, message = "Report must not exceed 20000 characters") String report) {
}
