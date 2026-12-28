package io.github.bharathbk77.devmate.mcp;

import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import io.github.bharathbk77.devmate.docs.dto.DocumentInfo;
import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.ai.mcp.McpToolNamePrefixGenerator;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Starts the MCP server on a free port and calls it over HTTP with a real MCP client. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpTests {

	/** The user from the test application.properties. */
	private static final String LOGIN = "Basic "
			+ Base64.getEncoder().encodeToString("devmate:test-password".getBytes(StandardCharsets.UTF_8));

	@LocalServerPort
	int port;

	@MockitoBean
	ChatModel chatModel;

	@MockitoBean
	DocumentService documentService;

	@Autowired
	McpClientTools defaultClientTools;

	@Autowired
	McpToolFilter toolFilter;

	@Autowired
	McpToolNamePrefixGenerator toolNames;

	McpSyncClient client;

	@BeforeEach
	void connect() {
		client = clientFor("http://localhost:" + port);
	}

	@AfterEach
	void disconnect() {
		client.close();
	}

	@Test
	void serverExposesOnlyReadOnlyTools() {
		var tools = client.listTools().tools();

		assertThat(tools).extracting(tool -> tool.name())
			.containsExactlyInAnyOrder("get_current_time", "list_documents", "search_documents");
		assertThat(tools).allMatch(tool -> tool.annotations().readOnlyHint());
	}

	@Test
	void chatCanCallToolsOfAnotherServer() {
		when(documentService.list()).thenReturn(List.of(new DocumentInfo("leave-policy.md", 3)));
		when(documentService.search(eq("paid leaves"), anyInt()))
			.thenReturn(List.of(new Document("24 paid leaves per year", Map.of("source", "leave-policy.md"))));

		List<ToolCallback> tools = toolsFrom(client, toolFilter);

		assertThat(call(tools, "mcp_list_documents", "{}")).contains("leave-policy.md (3 chunks)");
		assertThat(call(tools, "mcp_search_documents", "{\"query\":\"paid leaves\"}")).contains("[leave-policy.md]",
				"24 paid leaves per year");
	}

	@Test
	void ignoresToolsThatAreNotMarkedReadOnly() {
		var readOnly = client.listTools().tools().getFirst();
		var unmarked = io.modelcontextprotocol.spec.McpSchema.Tool.builder("delete_everything", Map.of("type", "object"))
			.build();

		assertThat(toolFilter.test(null, readOnly)).isTrue();
		assertThat(toolFilter.test(null, unmarked)).isFalse();
	}

	@Test
	void chatHasNoRemoteToolsWhenClientIsOffOrServerIsDown() {
		assertThat(defaultClientTools.list()).isEmpty();

		try (McpSyncClient unreachable = clientFor("http://localhost:1")) {
			assertThat(toolsFrom(unreachable, toolFilter)).isEmpty();
		}
	}

	private static McpSyncClient clientFor(String url) {
		return McpClient.sync(HttpClientStreamableHttpTransport.builder(url)
			.requestBuilder(HttpRequest.newBuilder().header("Authorization", LOGIN))
			.build()).build();
	}

	private List<ToolCallback> toolsFrom(McpSyncClient mcpClient, McpToolFilter filter) {
		var provider = SyncMcpToolCallbackProvider.builder()
			.mcpClients(List.of(mcpClient))
			.toolFilter(filter)
			.toolNamePrefixGenerator(toolNames)
			.build();
		var beans = new StaticListableBeanFactory(Map.of("mcpTools", provider));
		return new McpClientTools(beans.getBeanProvider(SyncMcpToolCallbackProvider.class)).list();
	}

	private static String call(List<ToolCallback> tools, String name, String input) {
		return tools.stream()
			.filter(tool -> tool.getToolDefinition().name().equals(name))
			.findFirst()
			.orElseThrow()
			.call(input);
	}

}
