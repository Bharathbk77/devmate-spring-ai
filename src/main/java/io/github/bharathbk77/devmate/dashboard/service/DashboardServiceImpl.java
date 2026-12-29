package io.github.bharathbk77.devmate.dashboard.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary;
import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary.AgentStat;
import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary.Approvals;
import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary.Integrations;
import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary.Operations;
import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary.Tokens;
import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary.ToolStat;
import io.github.bharathbk77.devmate.docs.dto.DocumentInfo;
import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Builds the dashboard snapshot directly from Micrometer metrics and live services.
 */
@Service
public class DashboardServiceImpl implements DashboardService {

	private final MeterRegistry meters;

	private final DocumentService documentService;

	private final ToolApprovalService approvalService;

	private final String chatProvider;

	private final String embeddingProvider;

	private final Map<String, String> modelsByProvider;

	private final int requestsPerMinuteLimit;

	private final Integrations integrations;

	public DashboardServiceImpl(MeterRegistry meters, DocumentService documentService,
			ToolApprovalService approvalService, @Value("${spring.ai.model.chat}") String chatProvider,
			@Value("${spring.ai.model.embedding}") String embeddingProvider,
			@Value("${spring.ai.ollama.chat.model:}") String ollamaModel,
			@Value("${spring.ai.google.genai.chat.model:}") String geminiModel,
			@Value("${spring.ai.anthropic.chat.model:}") String anthropicModel,
			@Value("${spring.ai.openai.chat.model:}") String openAiModel,
			@Value("${devmate.limits.ai-requests-per-minute}") int requestsPerMinuteLimit,
			@Value("${spring.ai.mcp.server.enabled:false}") boolean mcpServer,
			@Value("${spring.ai.mcp.client.enabled:false}") boolean mcpClient,
			@Value("${spring.mail.username:}") String mailUser,
			@Value("${spring.mail.password:}") String mailPassword,
			@Value("${management.tracing.export.enabled:false}") boolean telemetry) {
		this.meters = meters;
		this.documentService = documentService;
		this.approvalService = approvalService;
		this.chatProvider = chatProvider;
		this.embeddingProvider = embeddingProvider;
		this.modelsByProvider = Map.of("ollama", ollamaModel, "google-genai", geminiModel, "anthropic", anthropicModel,
				"openai", openAiModel);
		this.requestsPerMinuteLimit = requestsPerMinuteLimit;
		boolean gmailConfigured = !mailUser.isBlank() && !mailPassword.isBlank();
		this.integrations = new Integrations(mcpServer, mcpClient, gmailConfigured, telemetry);
	}

	@Override
	public DashboardSummary summary() {
		List<DocumentInfo> docs = documentService.list();
		int totalChunks = docs.stream().mapToInt(DocumentInfo::chunks).sum();
		ToolApprovalService.Counts approvalCounts = approvalService.counts();

		return new DashboardSummary("UP", chatProvider, resolveChatModel(), embeddingProvider, docs.size(),
				totalChunks, readTokens(), readOperations("chat"), readOperations("embedding"), readAgents(),
				readTools(),
				new Approvals(approvalCounts.pending(), approvalCounts.approved(), approvalCounts.rejected(),
						approvalCounts.failed()),
				requestsPerMinuteLimit, integrations);
	}

	private String resolveChatModel() {
		String model = modelsByProvider.getOrDefault(chatProvider, "");
		return model.isBlank() ? chatProvider : model;
	}

	private Tokens readTokens() {
		long input = 0;
		long output = 0;
		for (Counter counter : meters.find("gen_ai.client.token.usage").counters()) {
			String type = counter.getId().getTag("gen_ai.token.type");
			long count = Math.round(counter.count());
			if ("input".equals(type)) {
				input += count;
			}
			else if ("output".equals(type)) {
				output += count;
			}
		}
		return new Tokens(input, output, input + output);
	}

	private Operations readOperations(String operationName) {
		long totalCount = 0;
		double totalSeconds = 0;
		double maxSeconds = 0;
		for (Timer timer : meters.find("gen_ai.client.operation").timers()) {
			String op = timer.getId().getTag("gen_ai.operation.name");
			if (!operationName.equals(op)) {
				continue;
			}
			totalCount += timer.count();
			totalSeconds += timer.totalTime(TimeUnit.SECONDS);
			maxSeconds = Math.max(maxSeconds, timer.max(TimeUnit.SECONDS));
		}
		double avg = totalCount == 0 ? 0 : totalSeconds / totalCount;
		return new Operations(totalCount, round2(avg), round2(maxSeconds));
	}

	private List<AgentStat> readAgents() {
		Map<String, double[]> totals = new HashMap<>();
		for (Timer timer : meters.find("devmate.agent").timers()) {
			String agent = timer.getId().getTag("agent");
			if (agent == null || agent.isBlank() || timer.count() == 0) {
				continue;
			}
			double[] acc = totals.computeIfAbsent(agent, ignored -> new double[3]);
			acc[0] += timer.count();
			acc[1] += timer.totalTime(TimeUnit.SECONDS);
			acc[2] = Math.max(acc[2], timer.max(TimeUnit.SECONDS));
		}
		return totals.entrySet()
			.stream()
			.map(entry -> {
				long count = Math.round(entry.getValue()[0]);
				double avg = count == 0 ? 0 : entry.getValue()[1] / count;
				return new AgentStat(entry.getKey(), count, round2(avg), round2(entry.getValue()[2]));
			})
			.sorted(Comparator.comparingDouble(AgentStat::avgSeconds).reversed())
			.toList();
	}

	private List<ToolStat> readTools() {
		Map<String, double[]> totals = new HashMap<>();
		for (Timer timer : meters.find("spring.ai.tool").timers()) {
			String name = timer.getId().getTag("spring.ai.tool.call.name");
			if (name == null || name.isBlank()) {
				name = timer.getId().getTag("name");
			}
			if (name == null || name.isBlank() || timer.count() == 0) {
				continue;
			}
			double[] acc = totals.computeIfAbsent(name, ignored -> new double[2]);
			acc[0] += timer.count();
			acc[1] += timer.totalTime(TimeUnit.SECONDS);
		}
		return totals.entrySet()
			.stream()
			.map(entry -> {
				long count = Math.round(entry.getValue()[0]);
				double avg = count == 0 ? 0 : entry.getValue()[1] / count;
				return new ToolStat(entry.getKey(), count, round2(avg));
			})
			.sorted(Comparator.comparingLong(ToolStat::count).reversed())
			.toList();
	}

	private static double round2(double value) {
		return Math.round(value * 100.0) / 100.0;
	}

}

