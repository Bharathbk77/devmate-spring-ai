package io.github.bharathbk77.devmate.image;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import io.github.bharathbk77.devmate.image.dto.ImageQuestion;
import io.github.bharathbk77.devmate.image.service.ImageServiceImpl;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses a fake model, so the tests need neither Ollama nor an API key. */
@SpringBootTest(properties = "spring.ai.model.chat=none")
@AutoConfigureMockMvc
@WithMockUser
class ImageControllerTests {

	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 0 };

	/** Images do not use documents, but the application needs a vector store to start. */
	@MockitoBean
	VectorStore vectorStore;

	@MockitoBean
	ChatModel chatModel;

	@Autowired
	MockMvc mvc;

	@Autowired
	ChatClient chatClient;

	@Value("classpath:prompts/image.st")
	Resource systemPrompt;

	@BeforeEach
	void modelAnswers() {
		when(chatModel.getOptions()).thenReturn(ChatOptions.builder().model("default-model").build());
		when(chatModel.call(any(Prompt.class)))
			.thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("A null pointer")))));
	}

	@Test
	void sendsTheImageAndTheQuestionToTheModel() throws Exception {
		// The declared type is wrong on purpose: the real type comes from the file content
		ask(new MockMultipartFile("image", "error.txt", "text/plain", PNG), "What does {this} mean?")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content").value("A null pointer"));

		Prompt prompt = sentPrompt();
		assertThat(prompt.getUserMessage().getText()).isEqualTo("What does {this} mean?");
		assertThat(prompt.getUserMessage().getMedia()).singleElement().satisfies(media -> {
			assertThat(media.getMimeType()).hasToString("image/png");
			assertThat(media.getDataAsByteArray()).isEqualTo(PNG);
		});
		assertThat(prompt.getOptions().getModel()).isEqualTo("default-model");
	}

	@Test
	void usesTheVisionModelWithOllama() {
		new ImageServiceImpl(chatClient, systemPrompt, "ollama", "vision-model")
			.ask(new ImageQuestion(new MockMultipartFile("image", PNG), "What is this?"));

		assertThat(sentPrompt().getOptions().getModel()).isEqualTo("vision-model");
	}

	@Test
	void rejectsFilesThatAreNotImages() throws Exception {
		ask(new MockMultipartFile("image", "fake.png", "image/png", "<script>".getBytes()), "What is this?")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.detail").value("The image must be a PNG, JPEG or WebP file"));
		verify(chatModel, never()).call(any(Prompt.class));
	}

	@Test
	void rejectsMissingImageAndBlankQuestion() throws Exception {
		mvc.perform(multipart("/api/images/ask").param("question", " "))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.image").value("Image is required"))
			.andExpect(jsonPath("$.errors.question").value("Question must not be blank"));
	}

	@Test
	void returnsBadGatewayWhenTheModelFails() throws Exception {
		when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("model not found"));
		ask(new MockMultipartFile("image", PNG), "What is this?").andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.detail").value("The AI service is unavailable. Please try again."));
	}

	private ResultActions ask(MockMultipartFile image, String question) throws Exception {
		return mvc.perform(multipart("/api/images/ask").file(image).param("question", question));
	}

	private Prompt sentPrompt() {
		var prompt = ArgumentCaptor.forClass(Prompt.class);
		verify(chatModel).call(prompt.capture());
		return prompt.getValue();
	}

}
