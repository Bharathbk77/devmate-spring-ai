package io.github.bharathbk77.devmate.review;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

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
class CodeReviewControllerTests {

	private static final String NOTHING = "{\"findings\":[]}";

	private static final String NULL_CART = """
			{"findings":[{"severity":"HIGH","title":"Null cart","problem":"Fails when cart is null."}]}""";

	private static final String REJECTED = "{\"approved\":false,\"feedback\":\"Also handle an empty cart\"}";

	/** Reviews do not use documents, but the application needs a vector store to start. */
	@MockitoBean
	VectorStore vectorStore;

	@Autowired
	MockMvc mvc;

	@Autowired
	TeamChatModel model;

	@BeforeEach
	void reset() {
		model.prompts.clear();
		model.replies.clear();
		model.reviewersMeet = new CyclicBarrier(2);
	}

	@Test
	void reviewsInParallelAndSkipsTheFixWhenNothingIsFound() throws Exception {
		model.script("bug reviewer", NOTHING);
		model.script("security reviewer", NOTHING);

		// The scripted reviewers wait for each other, so this fails if they run one by one
		review("int a = 1; {name}").andExpect(status().isOk())
			.andExpect(jsonPath("$.bugs.length()").value(0))
			.andExpect(jsonPath("$.security.length()").value(0))
			.andExpect(jsonPath("$.fix").isEmpty());
		assertThat(model.prompts).hasSize(2).allMatch(prompt -> prompt.contains("int a = 1; {name}"));
	}

	@Test
	void sendsTheFixBackWithFeedbackUntilItIsApproved() throws Exception {
		model.script("bug reviewer", NULL_CART);
		model.script("security reviewer", NOTHING);
		model.script("fixer", fix("first"), fix("second"));
		model.script("checker", REJECTED, "{\"approved\":true,\"feedback\":\"\"}");

		review("cart.pay()").andExpect(status().isOk())
			.andExpect(jsonPath("$.bugs[0].title").value("Null cart"))
			.andExpect(jsonPath("$.fix.code").value("second"))
			.andExpect(jsonPath("$.fix.approved").value(true))
			.andExpect(jsonPath("$.fix.attempts").value(2));
		assertThat(model.prompts).anyMatch(
				prompt -> prompt.contains("You are the fixer") && prompt.contains("Also handle an empty cart"));
	}

	@Test
	void stopsAfterTwoAttemptsAndSaysTheFixIsNotApproved() throws Exception {
		model.script("bug reviewer", NOTHING);
		model.script("security reviewer", NULL_CART);
		model.script("fixer", fix("first"), fix("second"));
		model.script("checker", REJECTED, REJECTED);

		review("cart.pay()").andExpect(status().isOk())
			.andExpect(jsonPath("$.fix.approved").value(false))
			.andExpect(jsonPath("$.fix.feedback").value("Also handle an empty cart"))
			.andExpect(jsonPath("$.fix.attempts").value(2));
	}

	@Test
	void returnsBadGatewayWhenOneReviewerFails() throws Exception {
		model.script("bug reviewer", NOTHING);

		review("cart.pay()").andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.detail").value("The AI service is unavailable. Please try again."));
	}

	@Test
	void rejectsBlankCode() throws Exception {
		review(" ").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.code").value("Code must not be blank"));
	}

	private ResultActions review(String code) throws Exception {
		return mvc.perform(
				post("/api/reviews").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"));
	}

	private static String fix(String code) {
		return "{\"code\":\"" + code + "\",\"explanation\":\"Added a check\"}";
	}

	/** Replies according to the agent that asks, because the reviewers run at the same time. */
	static class TeamChatModel implements ChatModel {

		final Map<String, Queue<String>> replies = new ConcurrentHashMap<>();

		final Queue<String> prompts = new ConcurrentLinkedQueue<>();

		volatile CyclicBarrier reviewersMeet;

		void script(String agent, String... texts) {
			replies.put("You are the " + agent + " in", new ArrayDeque<>(List.of(texts)));
		}

		@Override
		public ChatResponse call(Prompt prompt) {
			String text = prompt.getContents();
			prompts.add(text);
			if (text.contains("reviewer in a code review team")) {
				try {
					reviewersMeet.await(5, TimeUnit.SECONDS);
				}
				catch (Exception ex) {
					throw new IllegalStateException("The reviewers did not run in parallel", ex);
				}
			}
			String reply = replies.entrySet()
				.stream()
				.filter(entry -> text.contains(entry.getKey()))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("Simulated provider failure"))
				.getValue()
				.remove();
			return new ChatResponse(List.of(new Generation(new AssistantMessage(reply))));
		}

	}

	@TestConfiguration
	static class TeamModelConfig {

		@Bean
		TeamChatModel teamChatModel() {
			return new TeamChatModel();
		}

	}

}
