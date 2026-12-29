package io.github.bharathbk77.devmate.security;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Flux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Sends real HTTP requests, so that the login is tested the way a browser or curl uses it. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityTests {

	private static final String QUESTION = """
			{"conversationId":"7b0c1f8e-2f4a-4c1b-9d53-0a6f5f0f2a11","message":"hi"}""";

	@LocalServerPort
	int port;

	@MockitoBean
	VectorStore vectorStore;

	@MockitoBean
	ChatModel chatModel;

	@ParameterizedTest
	@ValueSource(strings = { "/", "/api/docs", "/api/dashboard", "/mcp", "/actuator", "/actuator/metrics" })
	void asksForLogin(String path) throws Exception {
		var response = send(request(path).GET());
		assertThat(response.statusCode()).isEqualTo(401);
		assertThat(response.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(
				value -> assertThat(value).startsWith("Basic"));
	}

	@Test
	void refusesAWrongPassword() throws Exception {
		assertThat(send(request("/api/docs").header("Authorization", login("wrong")).GET()).statusCode())
			.isEqualTo(401);
	}

	@Test
	void healthCheckNeedsNoLogin() throws Exception {
		assertThat(send(request("/actuator/health").GET()).statusCode()).isEqualTo(200);
	}

	@Test
	void streamsAnAnswerAfterLogin() throws Exception {
		when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
		when(chatModel.stream(any(Prompt.class)))
			.thenReturn(Flux.just(new ChatResponse(List.of(new Generation(new AssistantMessage("hello"))))));

		var response = send(ask("/api/chat/stream").header("Sec-Fetch-Site", "same-origin"));
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("hello");
	}

	@Test
	void refusesChangesSentByAnotherWebsite() throws Exception {
		assertThat(send(ask("/api/chat").header("Sec-Fetch-Site", "cross-site")).statusCode()).isEqualTo(403);
	}

	private HttpRequest.Builder ask(String path) {
		return request(path).header("Authorization", login("test-password"))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(QUESTION));
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
	}

	private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		try (var client = HttpClient.newHttpClient()) {
			return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
		}
	}

	private static String login(String password) {
		return "Basic "
				+ Base64.getEncoder().encodeToString(("devmate:" + password).getBytes(StandardCharsets.UTF_8));
	}

}
