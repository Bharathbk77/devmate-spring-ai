package io.github.bharathbk77.devmate.tools.dto;

import java.util.UUID;

/**
 * Represents a sensitive tool call waiting for user approval.
 *
 * @param id approval request id
 * @param toolName name of the tool requesting execution
 * @param description human-readable summary of what the tool will do
 */
public record PendingApproval(UUID id, String toolName, String description) {
}

