package io.github.bharathbk77.devmate.chat;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
class ChatConfig {

	/** The injected builder is already wired to whichever provider is active. */
	@Bean
	ChatClient chatClient(ChatClient.Builder builder, @Value("classpath:prompts/system.st") Resource systemPrompt) {
		return builder.defaultSystem(systemPrompt).build();
	}

}
