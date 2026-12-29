package io.github.bharathbk77.devmate.tools.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import io.github.bharathbk77.devmate.tools.dto.ApprovalResult;
import io.github.bharathbk77.devmate.tools.dto.PendingApproval;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Holds sensitive tool calls until the user explicitly approves or rejects them.
 */
@Service
public class ToolApprovalService {

	private static final Logger log = LoggerFactory.getLogger(ToolApprovalService.class);

	private record Entry(PendingApproval approval, Supplier<String> action) {
	}

	private final Map<UUID, Entry> pending = new ConcurrentHashMap<>();

	/** The newest decisions by approval id. The model reads them, because it does not see the click. */
	private final Map<UUID, ApprovalResult> decisions = Collections.synchronizedMap(new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<UUID, ApprovalResult> eldest) {
			return size() > 10;
		}
	});

	private final AtomicReference<PendingApproval> latestApproval = new AtomicReference<>();

	public PendingApproval register(String toolName, String description, Supplier<String> action) {
		UUID id = UUID.randomUUID();
		PendingApproval approval = new PendingApproval(id, toolName, description);
		pending.put(id, new Entry(approval, action));
		latestApproval.set(approval);
		return approval;
	}

	public PendingApproval consumeCurrentApproval() {
		return latestApproval.getAndSet(null);
	}

	public ApprovalResult approve(UUID id) {
		Entry entry = pending.remove(id);
		if (entry == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pending approval not found");
		}
		try {
			return decided(id, new ApprovalResult("APPROVED", entry.action().get()));
		}
		catch (RuntimeException ex) {
			log.error("Approved action {} failed", entry.approval().toolName(), ex);
			return decided(id, new ApprovalResult("FAILED", "The action was approved but failed. Check the server log."));
		}
	}

	public ApprovalResult reject(UUID id) {
		Entry entry = pending.remove(id);
		if (entry == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pending approval not found");
		}
		return decided(id, new ApprovalResult("REJECTED", "Action rejected by user."));
	}

	/** Counts of pending and recent approval outcomes for the dashboard. */
	public record Counts(int pending, int approved, int rejected, int failed) {
	}

	/** One line per recent decision, or an empty text. */
	public String describeDecisions() {
		synchronized (decisions) {
			return decisions.entrySet()
				.stream()
				.map(entry -> "- id " + entry.getKey() + ": " + entry.getValue().status() + ". "
						+ entry.getValue().message())
				.collect(Collectors.joining("\n"));
		}
	}

	public Counts counts() {
		int approved = 0;
		int rejected = 0;
		int failed = 0;
		synchronized (decisions) {
			for (ApprovalResult result : decisions.values()) {
				switch (result.status()) {
					case "APPROVED" -> approved++;
					case "REJECTED" -> rejected++;
					case "FAILED" -> failed++;
					default -> {
					}
				}
			}
		}
		return new Counts(pending.size(), approved, rejected, failed);
	}

	private ApprovalResult decided(UUID id, ApprovalResult result) {
		decisions.put(id, result);
		return result;
	}

}

