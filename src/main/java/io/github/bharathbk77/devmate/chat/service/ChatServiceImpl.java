package io.github.bharathbk77.devmate.chat.service;

import io.github.bharathbk77.devmate.chat.dto.ChatReply;
import io.github.bharathbk77.devmate.chat.dto.ChatRequest;
import io.github.bharathbk77.devmate.exception.AiProviderException;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/**
 * Default {@link ChatService} implementation backed by Spring AI's {@link ChatClient}.
 */
@Service
public class ChatServiceImpl implements ChatService {

	private final ChatClient chatClient;

	public ChatServiceImpl(ChatClient chatClient) {
		this.chatClient = chatClient;
	}

	@Override
	public ChatReply chat(ChatRequest request) {
		try {
			String content = chatClient.prompt().user(request.message()).call().content();
			if (content == null) {
				throw new AiProviderException("AI provider returned an empty response");
			}
			return new ChatReply(content);
		}
		catch (AiProviderException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			throw new AiProviderException("Failed to get response from AI provider: " + ex.getMessage(), ex);
		}
	}

	@Override
	public Flux<ChatReply> stream(ChatRequest request) {
		return chatClient.prompt()
			.user(request.message())
			.stream()
			.content()
			.map(ChatReply::new)
			.onErrorMap(RuntimeException.class,
					ex -> ex instanceof AiProviderException ? ex
							: new AiProviderException("Failed to stream response from AI provider: " + ex.getMessage(),
									ex));
	}

}

