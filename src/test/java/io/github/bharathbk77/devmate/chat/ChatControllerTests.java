package io.github.bharathbk77.devmate.chat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import reactor.core.publisher.Flux;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses a fake model, so the tests need neither Ollama nor an API key. */
@SpringBootTest(properties = "spring.ai.model.chat=none")
@AutoConfigureMockMvc
class ChatControllerTests {

	@Autowired
	MockMvc mvc;

	@Test
	void returnsAnswerAndSendsSystemPrompt() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"hi\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content").value(containsString("You are DevMate")))
			.andExpect(jsonPath("$.content").value(containsString("hi")));
	}

	@Test
	void streamsChunksWithSpacesPreserved() throws Exception {
		var result = mvc
			.perform(post("/api/chat/stream").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"hi\"}"))
			.andReturn();
		mvc.perform(asyncDispatch(result))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("{\"content\":\" world\"}")));
	}

	@Test
	void rejectsBlankMessageWithProblemDetail() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\" \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.title").value("Validation Error"))
			.andExpect(jsonPath("$.errors.message").value("Message must not be blank"));
	}

	@Test
	void returnsBadGatewayWhenAiProviderFails() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"trigger-error\"}"))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.title").value("AI Provider Error"))
			.andExpect(jsonPath("$.detail").value("The AI service is unavailable. Please try again."))
			.andExpect(content().string(not(containsString("Simulated provider failure"))));
	}

	@TestConfiguration
	static class FakeModelConfig {

		@Bean
		ChatModel fakeChatModel() {
			return new ChatModel() {
				@Override
				public ChatResponse call(Prompt prompt) {
					if (prompt.getContents().contains("trigger-error")) {
						throw new IllegalStateException("Simulated provider failure");
					}
					return reply(prompt.getContents());
				}

				@Override
				public Flux<ChatResponse> stream(Prompt prompt) {
					return Flux.just(reply("hello"), reply(" world"));
				}
			};
		}

		private static ChatResponse reply(String text) {
			return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
		}

	}

}
