package io.github.bharathbk77.devmate.chat.service;

import java.util.List;
import java.util.UUID;

import io.github.bharathbk77.devmate.chat.dto.ChatMessage;
import io.github.bharathbk77.devmate.chat.dto.ChatReply;
import io.github.bharathbk77.devmate.chat.dto.ChatRequest;
import reactor.core.publisher.Flux;

/**
 * Service contract for synchronous and streaming AI chat interactions.
 */
public interface ChatService {

	/**
	 * Sends a user prompt to the active AI model and waits for the complete reply.
	 * @param request validated chat request
	 * @return generated reply
	 */
	ChatReply chat(ChatRequest request);

	/**
	 * Streams the AI model's response chunk by chunk.
	 * @param request validated chat request
	 * @return reactive stream of reply chunks
	 */
	Flux<ChatReply> stream(ChatRequest request);

	/**
	 * Reads the full stored conversation, oldest message first.
	 * @param conversationId conversation to read
	 * @return messages, or an empty list if the conversation does not exist
	 */
	List<ChatMessage> history(UUID conversationId);

	/**
	 * Deletes a conversation and all its messages.
	 * @param conversationId conversation to delete
	 */
	void delete(UUID conversationId);

}

