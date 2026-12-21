package io.github.bharathbk77.devmate.chat.dto;

import java.util.List;

import io.github.bharathbk77.devmate.tools.dto.PendingApproval;

/**
 * Response payload containing the AI model's generated text or stream chunk.
 *
 * @param content generated text content
 * @param citations distinct document sources used to answer the question
 * @param pendingApproval optional tool call waiting for user approval
 */
public record ChatReply(String content, List<String> citations, PendingApproval pendingApproval) {

	public ChatReply(String content) {
		this(content, List.of(), null);
	}

	public ChatReply(String content, List<String> citations) {
		this(content, citations, null);
	}

}
