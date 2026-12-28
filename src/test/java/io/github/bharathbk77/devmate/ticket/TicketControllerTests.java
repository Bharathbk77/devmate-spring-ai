package io.github.bharathbk77.devmate.ticket;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses a scripted model, so the tests need neither Ollama nor an API key. */
@SpringBootTest(properties = "spring.ai.model.chat=none")
@AutoConfigureMockMvc
@WithMockUser
class TicketControllerTests {

	private static final String COMPLETE = """
			{"title":"Checkout fails","category":"BACKEND","severity":"HIGH","summary":"Checkout returns 500.",
			"possibleCause":"Possibly a null cart.","suggestedFix":"Check the cart lookup.","missingInformation":["App version"]}""";

	private static final String NO_SEVERITY = COMPLETE.replace("\"severity\":\"HIGH\",", "");

	/** Tickets do not use documents, but the application needs a vector store to start. */
	@MockitoBean
	VectorStore vectorStore;

	@Autowired
	MockMvc mvc;

	@Autowired
	ScriptedChatModel model;

	@BeforeEach
	void reset() {
		model.prompts.clear();
		model.replies.clear();
	}

	@Test
	void returnsTypedAnalysis() throws Exception {
		model.replies.add(COMPLETE);
		analyze("checkout is broken").andExpect(status().isOk())
			.andExpect(jsonPath("$.severity").value("HIGH"))
			.andExpect(jsonPath("$.category").value("BACKEND"))
			.andExpect(jsonPath("$.missingInformation[0]").value("App version"));
		assertThat(model.prompts.getFirst()).contains("triages bug reports");
	}

	@Test
	void acceptsCodeWithBraces() throws Exception {
		model.replies.add(COMPLETE);
		analyze("if (cart == null) { throw new X(); } {name}").andExpect(status().isOk());
		assertThat(model.prompts.getFirst()).contains("{ throw new X(); } {name}");
	}

	@Test
	void asksAgainWhenReplyIsIncomplete() throws Exception {
		model.replies.add(NO_SEVERITY);
		model.replies.add(COMPLETE);
		analyze("checkout is broken").andExpect(status().isOk()).andExpect(jsonPath("$.severity").value("HIGH"));
		assertThat(model.prompts).hasSize(2);
	}

	@Test
	void returnsBadGatewayWhenReplyStaysIncomplete() throws Exception {
		for (int i = 0; i < 10; i++) {
			model.replies.add(NO_SEVERITY);
		}
		analyze("checkout is broken").andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.title").value("AI Provider Error"));
	}

	@Test
	void rejectsBlankReport() throws Exception {
		analyze(" ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.report").value("Report must not be blank"));
	}

	private ResultActions analyze(String report) throws Exception {
		return mvc.perform(post("/api/tickets/analyze").contentType(MediaType.APPLICATION_JSON)
			.content("{\"report\":\"" + report + "\"}"));
	}

	/** Returns the queued replies in order and records each prompt. */
	static class ScriptedChatModel implements ChatModel {

		final Deque<String> replies = new ArrayDeque<>();

		final Deque<String> prompts = new ArrayDeque<>();

		@Override
		public ChatResponse call(Prompt prompt) {
			prompts.add(prompt.getContents());
			return new ChatResponse(List.of(new Generation(new AssistantMessage(replies.remove()))));
		}

	}

	@TestConfiguration
	static class ScriptedModelConfig {

		@Bean
		ScriptedChatModel scriptedChatModel() {
			return new ScriptedChatModel();
		}

	}

}
