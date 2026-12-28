package io.github.bharathbk77.devmate.mcp;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

import io.github.bharathbk77.devmate.docs.service.DocumentService;
import org.springframework.ai.document.Document;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * Tools that other AI applications can call at {@code /mcp}.
 * <p>
 * Calls to it skip the Approve button, so only add read-only tools here. Email and delete tools stay in
 * {@link io.github.bharathbk77.devmate.tools.DevMateTools}, which is used by the chat only.
 */
@Component
class DevMateMcpServer {

	private static final int MAX_RESULTS = 4;

	private final DocumentService documentService;

	DevMateMcpServer(DocumentService documentService) {
		this.documentService = documentService;
	}

	@McpTool(name = "get_current_time", description = "Get the current date and time of the DevMate server",
			annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
	String getCurrentTime() {
		return ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
	}

	@McpTool(name = "list_documents", description = "List the documents in the DevMate knowledge base",
			annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
	String listDocuments() {
		var docs = documentService.list();
		if (docs.isEmpty()) {
			return "The knowledge base is empty.";
		}
		return docs.stream()
			.map(doc -> doc.title() + " (" + doc.chunks() + " chunks)")
			.collect(Collectors.joining("\n"));
	}

	@McpTool(name = "search_documents",
			description = "Search the DevMate knowledge base and return the most relevant excerpts with their source",
			annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
	String searchDocuments(@McpToolParam(description = "What to look for, in plain language") String query) {
		List<Document> docs = documentService.search(query, MAX_RESULTS);
		if (docs.isEmpty()) {
			return "No matching documents found.";
		}
		return docs.stream()
			.map(doc -> "[" + doc.getMetadata().getOrDefault("source", "doc") + "]\n" + doc.getText())
			.collect(Collectors.joining("\n\n"));
	}

}
