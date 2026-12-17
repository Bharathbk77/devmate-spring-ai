package io.github.bharathbk77.devmate.ticket.service;

import io.github.bharathbk77.devmate.ticket.dto.TicketAnalysis;
import io.github.bharathbk77.devmate.ticket.dto.TicketRequest;

/**
 * Service contract for turning free-text bug reports into structured data.
 */
public interface TicketService {

	/**
	 * Analyses a bug report.
	 * @param request validated ticket request
	 * @return complete analysis with every field filled in
	 */
	TicketAnalysis analyze(TicketRequest request);

}
