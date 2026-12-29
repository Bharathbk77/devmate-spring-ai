package io.github.bharathbk77.devmate.chat.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import io.github.bharathbk77.devmate.chat.dto.ChatMessage;
import io.github.bharathbk77.devmate.chat.dto.ChatReply;
import io.github.bharathbk77.devmate.chat.dto.ChatRequest;
import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.github.bharathbk77.devmate.exception.AiProviderException;
import io.github.bharathbk77.devmate.mcp.McpClientTools;
import io.github.bharathbk77.devmate.tools.DevMateTools;
import io.github.bharathbk77.devmate.tools.dto.PendingApproval;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.document.Document;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/**
 * Default {@link ChatService} implementation backed by Spring AI's {@link ChatClient}.
 */
@Service
public class ChatServiceImpl implements ChatService {

	private final ChatClient chatClient;

	private final SessionService sessionService;

	private final DocumentService documentService;

	private final DevMateTools devMateTools;

	private final McpClientTools mcpClientTools;

	private final ToolApprovalService approvalService;

	private final List<Advisor> memory;

	private final String systemPrompt;

	public ChatServiceImpl(ChatClient chatClient, SessionService sessionService, DocumentService documentService,
			DevMateTools devMateTools, McpClientTools mcpClientTools, ToolApprovalService approvalService,
			@Value("classpath:prompts/system.st") Resource systemPrompt) {
		this.chatClient = chatClient;
		this.sessionService = sessionService;
		this.documentService = documentService;
		this.devMateTools = devMateTools;
		this.mcpClientTools = mcpClientTools;
		this.approvalService = approvalService;
		// After 10 questions the model is sent only the last 5 with their answers. This keeps
		// prompts small. Older messages stay in the database and in history().
		this.memory = SessionAdvisors.builder(sessionService)
			.compaction(new TurnCountTrigger(10), WindowCompactionStrategy.builder().lastTurns(5).build())
			.build();
		try {
			this.systemPrompt = systemPrompt.getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Override
	public ChatReply chat(ChatRequest request) {
		try {
			List<Document> docs = documentService.search(request.message(), 4);
			String content = prompt(request, docs).call().content();
			if (content == null) {
				throw new AiProviderException("AI provider returned an empty response");
			}
			return new ChatReply(content, extractCitations(docs), approvalService.consumeCurrentApproval());
		}
		catch (AiProviderException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			throw new AiProviderException(ex);
		}
	}

	@Override
	public Flux<ChatReply> stream(ChatRequest request) {
		List<Document> docs = documentService.search(request.message(), 4);
		List<String> citations = extractCitations(docs);
		Flux<ChatReply> chunks = prompt(request, docs).stream()
			.content()
			.map(ChatReply::new)
			.onErrorMap(RuntimeException.class,
					ex -> ex instanceof AiProviderException ? ex : new AiProviderException(ex));
		return chunks.concatWith(Flux.defer(() -> {
			PendingApproval approval = approvalService.consumeCurrentApproval();
			if (citations.isEmpty() && approval == null) {
				return Flux.empty();
			}
			return Flux.just(new ChatReply("", citations, approval));
		}));
	}

	@Override
	public List<ChatMessage> history(UUID conversationId) {
		return sessionService.getEvents(conversationId.toString())
			.stream()
			.filter(event -> event.hasMessage() && !event.isSynthetic())
			.filter(ChatServiceImpl::isVisible)
			.map(event -> new ChatMessage(event.getMessageType().getValue(), event.getMessage().getText()))
			.toList();
	}

	@Override
	public void delete(UUID conversationId) {
		sessionService.delete(conversationId.toString());
	}

	/** The advisors load earlier messages before the call and save the new ones after it. */
	private ChatClient.ChatClientRequestSpec prompt(ChatRequest request, List<Document> docs) {
		ChatClient.ChatClientRequestSpec spec = chatClient.prompt()
			.tools(devMateTools)
			.tools(mcpClientTools.list())
			.advisors(memory)
			.advisors(SessionAdvisors.session(request.conversationId().toString()))
			.user(request.message());
		// Not part of the user message, because that is saved and shown in the history.
		// system() replaces the default prompt, so the default is repeated here.
		String system = systemPrompt;
		String decisions = approvalService.describeDecisions();
		if (!decisions.isEmpty()) {
			system += "\n\nThe user already decided these approvals. This is newer than the tool results in the chat:\n"
					+ decisions;
		}
		if (!docs.isEmpty()) {
			system += "\n\nUse the following documentation excerpts when relevant, and cite their source names:\n\n"
					+ docs.stream().map(ChatServiceImpl::asData).collect(Collectors.joining("\n\n"));
		}
		return spec.system(system);
	}

	/** Marks the text as data. Without this, an uploaded file could pose as part of the system prompt. */
	private static String asData(Document doc) {
		String text = "Source: " + doc.getMetadata().getOrDefault("source", "doc") + "\n" + doc.getText();
		// A file must not be able to end its own block early
		return "<document>\n" + text.replaceAll("(?i)<\\s*/?\\s*document", "[document") + "\n</document>";
	}

	private static List<String> extractCitations(List<Document> docs) {
		return docs.stream()
			.map(doc -> doc.getMetadata().get("source"))
			.filter(Objects::nonNull)
			.map(Object::toString)
			.distinct()
			.toList();
	}

	private static boolean isVisible(SessionEvent event) {
		MessageType type = event.getMessageType();
		String text = event.getMessage().getText();
		return (type == MessageType.USER || type == MessageType.ASSISTANT) && text != null && !text.isBlank();
	}

}

