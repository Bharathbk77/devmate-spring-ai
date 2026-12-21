package io.github.bharathbk77.devmate.chat.service;

import java.util.List;
import java.util.UUID;

import io.github.bharathbk77.devmate.chat.dto.ChatMessage;
import io.github.bharathbk77.devmate.chat.dto.ChatReply;
import io.github.bharathbk77.devmate.chat.dto.ChatRequest;
import io.github.bharathbk77.devmate.exception.AiProviderException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/**
 * Default {@link ChatService} implementation backed by Spring AI's {@link ChatClient}.
 */
@Service
public class ChatServiceImpl implements ChatService {

	private final ChatClient chatClient;

	private final SessionService sessionService;

	private final List<Advisor> memory;

	public ChatServiceImpl(ChatClient chatClient, SessionService sessionService) {
		this.chatClient = chatClient;
		this.sessionService = sessionService;
		// After 10 questions the model is sent only the last 5 with their answers. This keeps
		// prompts small. Older messages stay in the database and in history().
		this.memory = SessionAdvisors.builder(sessionService)
			.compaction(new TurnCountTrigger(10), WindowCompactionStrategy.builder().lastTurns(5).build())
			.build();
	}

	@Override
	public ChatReply chat(ChatRequest request) {
		try {
			String content = prompt(request).call().content();
			if (content == null) {
				throw new AiProviderException("AI provider returned an empty response");
			}
			return new ChatReply(content);
		}
		catch (AiProviderException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			throw new AiProviderException(ex);
		}
	}

	@Override
	public Flux<ChatReply> stream(ChatRequest request) {
		return prompt(request).stream()
			.content()
			.map(ChatReply::new)
			.onErrorMap(RuntimeException.class,
					ex -> ex instanceof AiProviderException ? ex : new AiProviderException(ex));
	}

	@Override
	public List<ChatMessage> history(UUID conversationId) {
		return sessionService.getEvents(conversationId.toString())
			.stream()
			.filter(event -> event.hasMessage() && !event.isSynthetic())
			.filter(ChatServiceImpl::isVisible)
			.map(event -> new ChatMessage(event.getMessageType().getValue(), event.getMessage().getText()))
			.toList();
	}

	@Override
	public void delete(UUID conversationId) {
		sessionService.delete(conversationId.toString());
	}

	/** The advisors load earlier messages before the call and save the new ones after it. */
	private ChatClient.ChatClientRequestSpec prompt(ChatRequest request) {
		return chatClient.prompt()
			.advisors(memory)
			.advisors(SessionAdvisors.session(request.conversationId().toString()))
			.user(request.message());
	}

	private static boolean isVisible(SessionEvent event) {
		MessageType type = event.getMessageType();
		String text = event.getMessage().getText();
		return (type == MessageType.USER || type == MessageType.ASSISTANT) && text != null && !text.isBlank();
	}

}

