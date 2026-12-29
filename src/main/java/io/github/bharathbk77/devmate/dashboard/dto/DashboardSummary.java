package io.github.bharathbk77.devmate.dashboard.dto;

import java.util.List;

/**
 * Snapshot of live AI usage, agent timings, knowledge base counts, and integration status.
 * Contains no secrets or user prompts.
 */
public record DashboardSummary(String status, String chatProvider, String chatModel, String embeddingProvider,
		int documents, int chunks, Tokens tokens, Operations chatCalls, Operations embeddingCalls,
		List<AgentStat> agents, List<ToolStat> tools, Approvals approvals, int requestsPerMinuteLimit,
		Integrations integrations) {

	public record Tokens(long input, long output, long total) {
	}

	public record Operations(long count, double avgSeconds, double maxSeconds) {
	}

	public record AgentStat(String name, long count, double avgSeconds, double maxSeconds) {
	}

	public record ToolStat(String name, long count, double avgSeconds) {
	}

	public record Approvals(int pending, int approved, int rejected, int failed) {
	}

	public record Integrations(boolean mcpServer, boolean mcpClient, boolean gmail, boolean telemetry) {
	}

}

