package io.github.bharathbk77.devmate.ticket.service;

import io.github.bharathbk77.devmate.exception.AiProviderException;
import io.github.bharathbk77.devmate.ticket.dto.TicketAnalysis;
import io.github.bharathbk77.devmate.ticket.dto.TicketRequest;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/**
 * Default {@link TicketService} implementation using Spring AI structured output.
 */
@Service
public class TicketServiceImpl implements TicketService {

	private final ChatClient chatClient;

	private final Resource systemPrompt;

	public TicketServiceImpl(ChatClient chatClient,
			@Value("classpath:prompts/ticket-analysis.st") Resource systemPrompt) {
		this.chatClient = chatClient;
		this.systemPrompt = systemPrompt;
	}

	@Override
	public TicketAnalysis analyze(TicketRequest request) {
		TicketAnalysis analysis;
		try {
			analysis = chatClient.prompt()
				.system(systemPrompt)
				.user(request.report())
				.call()
				// The provider is told to follow the schema. The reply is then checked
				// against it, and the model is asked again if it does not match.
				.entity(TicketAnalysis.class, spec -> spec.useProviderStructuredOutput().validateSchema());
		}
		catch (RuntimeException ex) {
			throw new AiProviderException(ex);
		}
		if (analysis == null) {
			throw new AiProviderException("AI provider returned an empty response");
		}
		return analysis;
	}

}
