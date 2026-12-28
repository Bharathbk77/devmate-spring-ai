package io.github.bharathbk77.devmate.image.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

/**
 * Form fields for a question about an image.
 *
 * @param image PNG, JPEG or WebP file
 * @param question what the user wants to know about it
 */
public record ImageQuestion(@NotNull(message = "Image is required") MultipartFile image,
		@NotBlank(message = "Question must not be blank") @Size(max = 2000, message = "Question must not exceed 2000 characters") String question) {
}
