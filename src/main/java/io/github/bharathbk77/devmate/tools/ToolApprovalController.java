package io.github.bharathbk77.devmate.tools;

import java.util.UUID;

import io.github.bharathbk77.devmate.tools.dto.ApprovalResult;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for approving or rejecting pending tool executions.
 */
@RestController
@RequestMapping("/api/tools/approvals")
class ToolApprovalController {

	private final ToolApprovalService approvalService;

	ToolApprovalController(ToolApprovalService approvalService) {
		this.approvalService = approvalService;
	}

	@PostMapping("/{id}/approve")
	ApprovalResult approve(@PathVariable UUID id) {
		return approvalService.approve(id);
	}

	@PostMapping("/{id}/reject")
	ApprovalResult reject(@PathVariable UUID id) {
		return approvalService.reject(id);
	}

}

