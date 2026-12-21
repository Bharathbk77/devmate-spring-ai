package io.github.bharathbk77.devmate.docs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for indexing a document into the RAG vector store.
 *
 * @param title document title or filename shown in citations
 * @param content raw text or markdown content to split and embed
 */
public record DocumentUploadRequest(
		@NotBlank(message = "Title must not be blank") @Size(max = 200, message = "Title must not exceed 200 characters") String title,
		@NotBlank(message = "Content must not be blank") @Size(max = 50000, message = "Content must not exceed 50000 characters") String content) {
}

