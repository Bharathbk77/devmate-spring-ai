package io.github.bharathbk77.devmate.tools.service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import io.github.bharathbk77.devmate.tools.dto.ApprovalResult;
import io.github.bharathbk77.devmate.tools.dto.PendingApproval;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Holds sensitive tool calls until the user explicitly approves or rejects them.
 */
@Service
public class ToolApprovalService {

	private record Entry(PendingApproval approval, Supplier<String> action) {
	}

	private final Map<UUID, Entry> pending = new ConcurrentHashMap<>();

	private final ThreadLocal<PendingApproval> currentRequestApproval = new ThreadLocal<>();

	public PendingApproval register(String toolName, String description, Supplier<String> action) {
		UUID id = UUID.randomUUID();
		PendingApproval approval = new PendingApproval(id, toolName, description);
		pending.put(id, new Entry(approval, action));
		currentRequestApproval.set(approval);
		return approval;
	}

	public PendingApproval consumeCurrentApproval() {
		PendingApproval approval = currentRequestApproval.get();
		currentRequestApproval.remove();
		return approval;
	}

	public ApprovalResult approve(UUID id) {
		Entry entry = pending.remove(id);
		if (entry == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pending approval not found");
		}
		String result = entry.action().get();
		return new ApprovalResult("APPROVED", result);
	}

	public ApprovalResult reject(UUID id) {
		Entry entry = pending.remove(id);
		if (entry == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pending approval not found");
		}
		return new ApprovalResult("REJECTED", "Action rejected by user.");
	}

}

