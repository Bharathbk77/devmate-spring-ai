package io.github.bharathbk77.devmate.docs.service;

import java.util.List;

import io.github.bharathbk77.devmate.docs.dto.DocumentInfo;
import io.github.bharathbk77.devmate.docs.dto.DocumentUploadRequest;
import org.springframework.ai.document.Document;

/**
 * Service for indexing documents into the vector store and retrieving relevant chunks.
 */
public interface DocumentService {

	/**
	 * Splits, embeds, and stores a document in the vector store.
	 * @param request validated document upload request
	 * @return summary with chunk count
	 */
	DocumentInfo ingest(DocumentUploadRequest request);

	/**
	 * Finds the most relevant document chunks for a user query.
	 * @param query user question
	 * @param topK maximum number of chunks to return
	 * @return matching documents
	 */
	List<Document> search(String query, int topK);

	/** Lists all indexed documents with their chunk counts. */
	List<DocumentInfo> list();

	/** Deletes all chunks belonging to the given document title. */
	void deleteByTitle(String title);

}

