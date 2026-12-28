package io.github.bharathbk77.devmate.image.service;

import io.github.bharathbk77.devmate.image.dto.ImageAnswer;
import io.github.bharathbk77.devmate.image.dto.ImageQuestion;

/**
 * Service contract for answering questions about images.
 */
public interface ImageService {

	/**
	 * Answers a question about an image. The image is not stored.
	 * @param question validated question with its image
	 * @return the model's answer
	 */
	ImageAnswer ask(ImageQuestion question);

}
