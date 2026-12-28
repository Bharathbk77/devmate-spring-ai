package io.github.bharathbk77.devmate.review.dto;

import java.util.List;

/**
 * Combined result of all agents.
 *
 * @param bugs problems found by the bug reviewer
 * @param security problems found by the security reviewer
 * @param fix the last proposed fix, or null when nothing was found
 */
public record CodeReview(List<Finding> bugs, List<Finding> security, Fix fix) {

	/**
	 * @param code the complete corrected code
	 * @param explanation what was changed
	 * @param approved whether the checker agent accepted the fix
	 * @param feedback what the checker still wants changed, if it did not accept the fix
	 * @param attempts how many fixes were written
	 */
	public record Fix(String code, String explanation, boolean approved, String feedback, int attempts) {
	}

}
