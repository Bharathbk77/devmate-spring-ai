package io.github.bharathbk77.devmate.chat.dto;

import java.util.List;

/**
 * Response payload containing the AI model's generated text or stream chunk.
 *
 * @param content generated text content
 * @param citations distinct document sources used to answer the question
 */
public record ChatReply(String content, List<String> citations) {

	public ChatReply(String content) {
		this(content, List.of());
	}

}
