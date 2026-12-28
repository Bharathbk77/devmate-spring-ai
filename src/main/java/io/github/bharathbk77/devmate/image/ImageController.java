package io.github.bharathbk77.devmate.image;

import io.github.bharathbk77.devmate.image.dto.ImageAnswer;
import io.github.bharathbk77.devmate.image.dto.ImageQuestion;
import io.github.bharathbk77.devmate.image.service.ImageService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for questions about an image, such as a screenshot of an error.
 */
@RestController
@RequestMapping("/api/images")
class ImageController {

	private final ImageService imageService;

	ImageController(ImageService imageService) {
		this.imageService = imageService;
	}

	@PostMapping(path = "/ask", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ImageAnswer ask(@Valid @ModelAttribute ImageQuestion question) {
		return imageService.ask(question);
	}

}
