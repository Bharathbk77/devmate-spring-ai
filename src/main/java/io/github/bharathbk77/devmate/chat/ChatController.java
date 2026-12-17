package io.github.bharathbk77.devmate.chat;

import io.github.bharathbk77.devmate.chat.dto.ChatReply;
import io.github.bharathbk77.devmate.chat.dto.ChatRequest;
import io.github.bharathbk77.devmate.chat.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * REST controller exposing synchronous and streaming chat endpoints.
 */
@RestController
@RequestMapping("/api/chat")
class ChatController {

	private final ChatService chatService;

	ChatController(ChatService chatService) {
		this.chatService = chatService;
	}

	/** Waits for the complete answer. */
	@PostMapping
	ChatReply chat(@Valid @RequestBody ChatRequest request) {
		return chatService.chat(request);
	}

	/**
	 * Sends the answer piece by piece as server-sent events. Chunks are wrapped in JSON
	 * because SSE clients strip a leading space from raw text, which would join words.
	 */
	@PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	Flux<ChatReply> stream(@Valid @RequestBody ChatRequest request) {
		return chatService.stream(request);
	}

}
