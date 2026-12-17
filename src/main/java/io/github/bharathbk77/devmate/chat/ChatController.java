package io.github.bharathbk77.devmate.chat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/chat")
class ChatController {

	private final ChatClient chatClient;

	ChatController(ChatClient chatClient) {
		this.chatClient = chatClient;
	}

	record ChatRequest(@NotBlank @Size(max = 8000) String message) {
	}

	record ChatReply(String content) {
	}

	/** Waits for the complete answer. */
	@PostMapping
	ChatReply chat(@Valid @RequestBody ChatRequest request) {
		return new ChatReply(chatClient.prompt().user(request.message()).call().content());
	}

	/**
	 * Sends the answer piece by piece as server-sent events. Chunks are wrapped in JSON
	 * because SSE clients strip a leading space from raw text, which would join words.
	 */
	@PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	Flux<ChatReply> stream(@Valid @RequestBody ChatRequest request) {
		return chatClient.prompt().user(request.message()).stream().content().map(ChatReply::new);
	}

}
