package io.github.bharathbk77.devmate.review.service;

import io.github.bharathbk77.devmate.review.dto.CodeReview;
import io.github.bharathbk77.devmate.review.dto.CodeReviewRequest;

/**
 * Service contract for reviewing code with several cooperating agents.
 */
public interface CodeReviewService {

	/**
	 * Reviews code and proposes a checked fix.
	 * @param request validated review request
	 * @return the findings, with a fix if there are any
	 */
	CodeReview review(CodeReviewRequest request);

}
