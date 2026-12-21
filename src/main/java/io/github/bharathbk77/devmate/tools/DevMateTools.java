package io.github.bharathbk77.devmate.tools;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.github.bharathbk77.devmate.tools.dto.PendingApproval;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Tools exposed to the AI model. Read-only tools run immediately; mutating tools require
 * user approval via {@link ToolApprovalService}.
 */
@Component
public class DevMateTools {

	private final DocumentService documentService;

	private final ToolApprovalService approvalService;

	public DevMateTools(DocumentService documentService, ToolApprovalService approvalService) {
		this.documentService = documentService;
		this.approvalService = approvalService;
	}

	@Tool(description = "Get the current server date and time")
	public String getCurrentTime() {
		return ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
	}

	@Tool(description = "List all documents currently indexed in the knowledge base")
	public String listIndexedDocuments() {
		var docs = documentService.list();
		if (docs.isEmpty()) {
			return "No documents are currently indexed.";
		}
		return docs.stream()
			.map(doc -> doc.title() + " (" + doc.chunks() + " chunks)")
			.collect(Collectors.joining(", "));
	}

	@Tool(description = "Request approval to delete a document from the knowledge base by its exact title")
	public String deleteDocument(@ToolParam(description = "Exact title of the document to delete") String title) {
		PendingApproval approval = approvalService.register("deleteDocument",
				"Delete document \"" + title + "\" from the knowledge base", () -> {
					documentService.deleteByTitle(title);
					return "Deleted \"" + title + "\" from the knowledge base.";
				});
		return "Pending user approval (id: " + approval.id()
				+ "). Ask the user to click Approve or Reject to confirm deleting \"" + title + "\".";
	}

}

