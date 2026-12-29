package io.github.bharathbk77.devmate.tools.dto;

/**
 * Outcome of approving or rejecting a pending tool call.
 *
 * @param status APPROVED, REJECTED or FAILED
 * @param message human-readable result
 */
public record ApprovalResult(String status, String message) {
}

