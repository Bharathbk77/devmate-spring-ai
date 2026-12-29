package io.github.bharathbk77.devmate.limits;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;

/** Sends real HTTP requests with low limits. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "devmate.limits.failed-logins=3", "devmate.limits.ai-requests-per-minute=2" })
class LimitTests {

	@LocalServerPort
	int port;

	@MockitoBean
	VectorStore vectorStore;

	@MockitoBean
	ChatModel chatModel;

	@Test
	void blocksOnlyTheAddressWithTooManyWrongPasswords() throws Exception {
		for (int i = 0; i < 3; i++) {
			assertThat(readDocs("203.0.113.1", "wrong").statusCode()).isEqualTo(401);
		}

		var blocked = readDocs("203.0.113.1", "test-password");
		assertThat(blocked.statusCode()).isEqualTo(429);
		assertThat(blocked.headers().firstValue("Retry-After")).isPresent();
		assertThat(blocked.body()).contains("Too many wrong passwords");

		assertThat(readDocs("203.0.113.2", "test-password").statusCode()).isEqualTo(200);
	}

	@Test
	void aClientCannotEscapeTheBlockByInventingAnAddress() throws Exception {
		// The proxy adds the real address at the end, after anything the client sent
		for (int i = 0; i < 3; i++) {
			readDocs("198.51.100." + i + ", 203.0.113.9", "wrong");
		}
		assertThat(readDocs("198.51.100.77, 203.0.113.9", "wrong").statusCode()).isEqualTo(429);
	}

	@Test
	void limitsAiRequestsButNotReading() throws Exception {
		// Blank reports are refused before the model is called, but they still count
		for (int i = 0; i < 2; i++) {
			assertThat(analyzeBlankReport().statusCode()).isEqualTo(400);
		}
		var limited = analyzeBlankReport();
		assertThat(limited.statusCode()).isEqualTo(429);
		assertThat(limited.headers().firstValue("Retry-After")).isPresent();
		assertThat(limited.body()).contains("Too many AI requests");

		assertThat(readDocs("203.0.113.3", "test-password").statusCode()).isEqualTo(200);
	}

	private HttpResponse<String> readDocs(String forwardedFor, String password) throws Exception {
		return send(request("/api/docs", password).header("X-Forwarded-For", forwardedFor).GET());
	}

	private HttpResponse<String> analyzeBlankReport() throws Exception {
		return send(request("/api/tickets/analyze", "test-password").header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString("{\"report\":\" \"}")));
	}

	private HttpRequest.Builder request(String path, String password) {
		String login = Base64.getEncoder().encodeToString(("devmate:" + password).getBytes(StandardCharsets.UTF_8));
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
			.header("Authorization", "Basic " + login);
	}

	private static HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		try (var client = HttpClient.newHttpClient()) {
			return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
		}
	}

}
