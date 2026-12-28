package io.github.bharathbk77.devmate.mcp;

import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.ai.mcp.McpToolNamePrefixGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Rules for the tools that DevMate takes from another MCP server. */
@Configuration
class McpClientConfig {

	/**
	 * Remote tools run without the Approve button, so only those marked read-only are accepted.
	 * The other server sets that mark itself, so connect only to servers you trust.
	 */
	@Bean
	McpToolFilter readOnlyMcpTools() {
		return (connection, tool) -> tool.annotations() != null
				&& Boolean.TRUE.equals(tool.annotations().readOnlyHint());
	}

	/** Two tools with the same name make the chat fail, so remote tools get their own prefix. */
	@Bean
	McpToolNamePrefixGenerator mcpToolNames() {
		return (connection, tool) -> "mcp_" + tool.name();
	}

}
