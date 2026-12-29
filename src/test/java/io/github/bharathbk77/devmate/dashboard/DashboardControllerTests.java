package io.github.bharathbk77.devmate.dashboard;

import java.time.Duration;
import java.util.List;

import io.github.bharathbk77.devmate.docs.dto.DocumentInfo;
import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = { "spring.ai.model.chat=ollama", "spring.ai.ollama.chat.model=qwen3:8b",
		"spring.ai.model.embedding=ollama", "spring.mail.username=me@example.com",
		"spring.mail.password=super-secret-mail-pw", "devmate.limits.ai-requests-per-minute=25" })
@AutoConfigureMockMvc
@WithMockUser
class DashboardControllerTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	MeterRegistry meters;

	@Autowired
	ToolApprovalService approvals;

	@MockitoBean
	DocumentService documentService;

	@MockitoBean
	VectorStore vectorStore;

	@MockitoBean
	ChatModel chatModel;

	@Test
	void returnsUsageMetricsAndStatusWithoutLeakingSecrets() throws Exception {
		when(documentService.list())
			.thenReturn(List.of(new DocumentInfo("arch.md", 4), new DocumentInfo("runbook.pdf", 6)));

		Counter.builder("gen_ai.client.token.usage").tag("gen_ai.token.type", "input").register(meters).increment(120);
		Counter.builder("gen_ai.client.token.usage").tag("gen_ai.token.type", "output").register(meters).increment(80);
		Timer.builder("gen_ai.client.operation").tag("gen_ai.operation.name", "chat").register(meters)
			.record(Duration.ofSeconds(3));
		Timer.builder("gen_ai.client.operation").tag("gen_ai.operation.name", "embedding").register(meters)
			.record(Duration.ofSeconds(1));
		Timer.builder("devmate.agent").tag("agent", "security reviewer").register(meters).record(Duration.ofSeconds(4));
		Timer.builder("devmate.agent").tag("agent", "bug reviewer").register(meters).record(Duration.ofSeconds(2));

		var pending = approvals.register("sendEmail", "Send email", () -> "sent");
		var approved = approvals.register("deleteDocument", "Delete doc", () -> "deleted");
		approvals.approve(approved.id());

		mvc.perform(get("/api/dashboard"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.chatProvider").value("ollama"))
			.andExpect(jsonPath("$.chatModel").value("qwen3:8b"))
			.andExpect(jsonPath("$.embeddingProvider").value("ollama"))
			.andExpect(jsonPath("$.documents").value(2))
			.andExpect(jsonPath("$.chunks").value(10))
			.andExpect(jsonPath("$.tokens.input").value(120))
			.andExpect(jsonPath("$.tokens.output").value(80))
			.andExpect(jsonPath("$.tokens.total").value(200))
			.andExpect(jsonPath("$.chatCalls.count").value(1))
			.andExpect(jsonPath("$.chatCalls.avgSeconds").value(3.0))
			.andExpect(jsonPath("$.embeddingCalls.count").value(1))
			.andExpect(jsonPath("$.embeddingCalls.avgSeconds").value(1.0))
			.andExpect(jsonPath("$.agents[0].name").value("security reviewer"))
			.andExpect(jsonPath("$.agents[1].name").value("bug reviewer"))
			.andExpect(jsonPath("$.approvals.pending").value(1))
			.andExpect(jsonPath("$.approvals.approved").value(1))
			.andExpect(jsonPath("$.requestsPerMinuteLimit").value(25))
			.andExpect(jsonPath("$.integrations.gmail").value(true))
			.andExpect(content().string(not(containsString("super-secret-mail-pw"))))
			.andExpect(content().string(not(containsString("me@example.com"))));

		// Clean up the pending entry created by this test
		approvals.reject(pending.id());
	}

}

