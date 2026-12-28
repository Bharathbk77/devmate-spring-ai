package io.github.bharathbk77.devmate.mcp;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** The tools of the connected MCP server, or none if the client is off or the server is down. */
@Component
public class McpClientTools {

	private static final Logger log = LoggerFactory.getLogger(McpClientTools.class);

	private final ObjectProvider<SyncMcpToolCallbackProvider> provider;

	public McpClientTools(ObjectProvider<SyncMcpToolCallbackProvider> provider) {
		this.provider = provider;
	}

	public List<ToolCallback> list() {
		SyncMcpToolCallbackProvider tools = provider.getIfAvailable();
		if (tools == null) {
			return List.of();
		}
		try {
			return List.of(tools.getToolCallbacks());
		}
		catch (RuntimeException ex) {
			log.warn("MCP server is unavailable, continuing without its tools: {}", ex.getMessage());
			return List.of();
		}
	}

}
