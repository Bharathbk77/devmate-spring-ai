package io.github.bharathbk77.devmate.observability;

import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks what is recorded about a request, and that the user's words are not. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class ObservabilityTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	Recorder recorder;

	@MockitoBean
	EmbeddingModel embeddingModel;

	@BeforeEach
	void reset() {
		recorder.steps.clear();
		when(embeddingModel.embed(anyString())).thenReturn(new float[] { 1, 0 });
	}

	@Test
	void recordsEachAgentAsPartOfTheRequest() throws Exception {
		mvc.perform(post("/api/reviews").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"int a = 1;\"}"))
			.andExpect(status().isOk());

		var agents = recorder.steps.stream().filter(step -> "devmate.agent".equals(step.getName())).toList();
		assertThat(agents).extracting(Observation.Context::getContextualName)
			.containsExactlyInAnyOrder("bug reviewer", "security reviewer");
		// The reviewers run on their own threads. Without a parent, each would be an unrelated trace.
		assertThat(agents).allSatisfy(agent -> {
			assertThat(agent.getParentObservation()).isNotNull();
			assertThat(agent.getParentObservation().getContextView().getName()).isEqualTo("http.server.requests");
		});

		mvc.perform(get("/actuator/metrics/devmate.agent"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.availableTags[?(@.tag == 'agent')].values[*]")
				.value(containsInAnyOrder("bug reviewer", "security reviewer")));
	}

	@Test
	void doesNotRecordTheQuestion() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
			.content("{\"conversationId\":\"" + UUID.randomUUID() + "\",\"message\":\"my secret question\"}"))
			.andExpect(status().isOk());

		assertThat(recorder.steps).extracting(Observation.Context::getName).contains("db.vector.client.operation");
		assertThat(recorder.steps).flatExtracting(Observation.Context::getAllKeyValues)
			.noneMatch(field -> field.toString().contains("my secret question"));
	}

	static class Recorder implements ObservationHandler<Observation.Context> {

		final Queue<Observation.Context> steps = new ConcurrentLinkedQueue<>();

		@Override
		public void onStop(Observation.Context context) {
			steps.add(context);
		}

		@Override
		public boolean supportsContext(Observation.Context context) {
			return true;
		}

	}

	@TestConfiguration
	static class RecorderConfig {

		@Bean
		Recorder recorder() {
			return new Recorder();
		}

		@Bean
		VectorStore vectorStore(EmbeddingModel embeddingModel, ObservationRegistry observations) {
			return SimpleVectorStore.builder(embeddingModel).observationRegistry(observations).build();
		}

		@Bean
		ChatModel chatModel() {
			return prompt -> new ChatResponse(List.of(new Generation(new AssistantMessage("{\"findings\":[]}"))));
		}

	}

}
