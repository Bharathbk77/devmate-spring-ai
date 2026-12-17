package io.github.bharathbk77.devmate.ticket;

import io.github.bharathbk77.devmate.ticket.dto.TicketAnalysis;
import io.github.bharathbk77.devmate.ticket.dto.TicketRequest;
import io.github.bharathbk77.devmate.ticket.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing bug report analysis.
 */
@RestController
@RequestMapping("/api/tickets")
class TicketController {

	private final TicketService ticketService;

	TicketController(TicketService ticketService) {
		this.ticketService = ticketService;
	}

	@PostMapping("/analyze")
	TicketAnalysis analyze(@Valid @RequestBody TicketRequest request) {
		return ticketService.analyze(request);
	}

}
