package io.github.bharathbk77.devmate.chat;

import java.util.List;
import java.util.UUID;

import io.github.bharathbk77.devmate.chat.dto.ChatMessage;
import io.github.bharathbk77.devmate.chat.dto.ChatReply;
import io.github.bharathbk77.devmate.chat.dto.ChatRequest;
import io.github.bharathbk77.devmate.chat.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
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

	/** There is no login yet: whoever knows the random id can read the conversation. */
	@GetMapping("/{conversationId}")
	List<ChatMessage> history(@PathVariable UUID conversationId) {
		return chatService.history(conversationId);
	}

	@DeleteMapping("/{conversationId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable UUID conversationId) {
		chatService.delete(conversationId);
	}

}
