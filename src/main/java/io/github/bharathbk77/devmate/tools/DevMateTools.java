package io.github.bharathbk77.devmate.tools;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.github.bharathbk77.devmate.tools.dto.PendingApproval;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.Store;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Tools exposed to the AI model. Read-only tools run immediately; mutating tools require
 * user approval via {@link ToolApprovalService}.
 */
@Component
public class DevMateTools {

	private final DocumentService documentService;

	private final ToolApprovalService approvalService;

	private final JavaMailSender mailSender;

	private final String mailFrom;

	private final String mailPassword;

	public DevMateTools(DocumentService documentService, ToolApprovalService approvalService,
			ObjectProvider<JavaMailSender> mailSender, @Value("${spring.mail.username:}") String mailFrom,
			@Value("${spring.mail.password:}") String mailPassword) {
		this.documentService = documentService;
		this.approvalService = approvalService;
		this.mailSender = mailSender.getIfAvailable();
		this.mailFrom = mailFrom;
		this.mailPassword = mailPassword;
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
		return waitingFor(approval);
	}

	@Tool(description = "Get calendar events for a given date (e.g. 2026-12-21 or today)")
	public String getCalendarEvents(@ToolParam(description = "Date to check") String date) {
		return "Calendar events for " + date + ": 10:00 AM - Daily Standup, 2:00 PM - Spring AI Architecture Review, 4:30 PM - 1:1 Sync.";
	}

	@Tool(description = "Search recent emails by keyword")
	public String searchEmails(@ToolParam(description = "Keyword to search in emails") String query) {
		return "Found 2 emails matching \"" + query + "\": "
				+ "[1] From: manager@company.com | Subject: Q4 Release Checklist | 'Please confirm Render deployment is live.' "
				+ "[2] From: devops@company.com | Subject: pgvector setup | 'Supabase pooler URL is ready.'";
	}

	@Tool(description = "Fetch the most recent emails from Gmail inbox (up to 10)")
	public String getRecentEmails(@ToolParam(description = "Number of recent emails to fetch, e.g. 5") int count) {
		if (mailFrom == null || mailFrom.isBlank() || mailPassword == null || mailPassword.isBlank()) {
			return "Gmail is not configured. Set GMAIL_USERNAME and GMAIL_APP_PASSWORD to read real emails.";
		}
		int limit = Math.max(1, Math.min(count, 10));
		Properties props = new Properties();
		props.put("mail.store.protocol", "imaps");
		try (Store store = Session.getInstance(props).getStore("imaps")) {
			store.connect("imap.gmail.com", mailFrom, mailPassword);
			try (Folder inbox = store.getFolder("INBOX")) {
				inbox.open(Folder.READ_ONLY);
				int total = inbox.getMessageCount();
				if (total == 0) {
					return "Inbox is empty.";
				}
				int start = Math.max(1, total - limit + 1);
				Message[] messages = inbox.getMessages(start, total);
				List<String> lines = new ArrayList<>();
				for (int i = messages.length - 1; i >= 0; i--) {
					Message m = messages[i];
					String from = m.getFrom() != null && m.getFrom().length > 0 ? m.getFrom()[0].toString() : "unknown";
					String body = extractText(m).replaceAll("\\s+", " ").trim();
					lines.add("- From: " + from + " | Subject: " + m.getSubject() + " | Date: " + m.getSentDate()
							+ " | Body: " + body);
				}
				return String.join("\n", lines);
			}
		}
		catch (Exception ex) {
			return "Failed to read Gmail inbox: " + ex.getMessage();
		}
	}

	private static String extractText(Part part) throws Exception {
		if (part.isMimeType("text/plain")) {
			Object content = part.getContent();
			return content != null ? content.toString() : "";
		}
		if (part.isMimeType("multipart/*")) {
			Multipart mp = (Multipart) part.getContent();
			for (int i = 0; i < mp.getCount(); i++) {
				String text = extractText(mp.getBodyPart(i));
				if (!text.isBlank()) {
					return text;
				}
			}
		}
		return "";
	}

	@Tool(description = "Request approval to send an email to a recipient")
	public String sendEmail(@ToolParam(description = "Recipient email address") String to,
			@ToolParam(description = "Email subject") String subject,
			@ToolParam(description = "Email body") String body) {
		PendingApproval approval = approvalService.register("sendEmail",
				"Send email to " + to + "\nSubject: " + subject + "\n\n" + body, () -> {
					if (mailSender != null && mailFrom != null && !mailFrom.isBlank()) {
						SimpleMailMessage message = new SimpleMailMessage();
						message.setFrom(mailFrom);
						message.setTo(to);
						message.setSubject(subject);
						message.setText(body);
						mailSender.send(message);
						return "Email sent to " + to + " via Gmail.";
					}
					return "No email was sent to " + to
							+ ", because Gmail is not set up. Set GMAIL_USERNAME and GMAIL_APP_PASSWORD.";
				});
		return waitingFor(approval);
	}

	private static String waitingFor(PendingApproval approval) {
		return "Not done yet. Approval id: " + approval.id()
				+ ". Tell the user to click the Approve or Reject button that DevMate shows below this answer. "
				+ "Typing approve in the chat does not work.";
	}

}
