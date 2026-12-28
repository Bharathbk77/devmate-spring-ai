package io.github.bharathbk77.devmate.review;

import io.github.bharathbk77.devmate.review.dto.CodeReview;
import io.github.bharathbk77.devmate.review.dto.CodeReviewRequest;
import io.github.bharathbk77.devmate.review.service.CodeReviewService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing the code review agents.
 */
@RestController
@RequestMapping("/api/reviews")
class CodeReviewController {

	private final CodeReviewService codeReviewService;

	CodeReviewController(CodeReviewService codeReviewService) {
		this.codeReviewService = codeReviewService;
	}

	@PostMapping
	CodeReview review(@Valid @RequestBody CodeReviewRequest request) {
		return codeReviewService.review(request);
	}

}
