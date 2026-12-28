package io.github.bharathbk77.devmate.image.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import io.github.bharathbk77.devmate.exception.AiProviderException;
import io.github.bharathbk77.devmate.image.dto.ImageAnswer;
import io.github.bharathbk77.devmate.image.dto.ImageQuestion;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.web.server.ResponseStatusException;

/**
 * Default {@link ImageService} that sends the image to the model together with the question.
 */
@Service
public class ImageServiceImpl implements ImageService {

	private final ChatClient chatClient;

	private final Resource systemPrompt;

	private final boolean ollama;

	private final String ollamaVisionModel;

	public ImageServiceImpl(ChatClient chatClient, @Value("classpath:prompts/image.st") Resource systemPrompt,
			@Value("${spring.ai.model.chat}") String provider,
			@Value("${devmate.image.ollama-model}") String ollamaVisionModel) {
		this.chatClient = chatClient;
		this.systemPrompt = systemPrompt;
		this.ollama = "ollama".equals(provider);
		this.ollamaVisionModel = ollamaVisionModel;
	}

	@Override
	public ImageAnswer ask(ImageQuestion question) {
		byte[] image = read(question);
		MimeType type = detectType(image);
		String answer;
		try {
			var prompt = chatClient.prompt()
				.system(systemPrompt)
				.user(user -> user.text(question.question()).media(type, new ByteArrayResource(image)));
			// The Ollama chat model cannot see images. Gemini can, so it keeps its usual model.
			if (ollama) {
				prompt = prompt.options(ChatOptions.builder().model(ollamaVisionModel));
			}
			answer = prompt.call().content();
		}
		catch (RuntimeException ex) {
			throw new AiProviderException(ex);
		}
		if (answer == null || answer.isBlank()) {
			throw new AiProviderException("AI provider returned an empty response");
		}
		return new ImageAnswer(answer);
	}

	private static byte[] read(ImageQuestion question) {
		try {
			return question.image().getBytes();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	/** Looks at the first bytes, because the file name and type sent by the client can be wrong. */
	private static MimeType detectType(byte[] image) {
		String start = new String(image, 0, Math.min(image.length, 12), StandardCharsets.ISO_8859_1);
		if (start.startsWith("\u0089PNG")) {
			return MimeType.valueOf("image/png");
		}
		if (start.startsWith("\u00ff\u00d8\u00ff")) {
			return MimeType.valueOf("image/jpeg");
		}
		if (start.startsWith("RIFF") && start.endsWith("WEBP")) {
			return MimeType.valueOf("image/webp");
		}
		throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The image must be a PNG, JPEG or WebP file");
	}

}
