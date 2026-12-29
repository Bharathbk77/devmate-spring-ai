package io.github.bharathbk77.devmate.review.service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.bharathbk77.devmate.exception.AiProviderException;
import io.github.bharathbk77.devmate.review.dto.CodeReview;
import io.github.bharathbk77.devmate.review.dto.CodeReviewRequest;
import io.github.bharathbk77.devmate.review.dto.Finding;
import io.github.bharathbk77.devmate.review.dto.Findings;
import io.github.bharathbk77.devmate.review.dto.FixCheck;
import io.github.bharathbk77.devmate.review.dto.ProposedFix;
import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/**
 * Combines two agent patterns. Each agent is the same model with a different system prompt.
 * <ol>
 * <li>Parallelization: the bug and security reviewers read the code at the same time.</li>
 * <li>Evaluator-optimizer: one agent writes a fix, another checks it and can send it back.</li>
 * </ol>
 * The agents have no tools, and the submitted code is never run.
 */
@Service
public class CodeReviewServiceImpl implements CodeReviewService {

	/** Limits time and cost, because the checker might never be satisfied. */
	private static final int MAX_ATTEMPTS = 2;

	private final ChatClient chatClient;

	private final ObservationRegistry observations;

	private final Resource bugPrompt;

	private final Resource securityPrompt;

	private final Resource fixPrompt;

	private final Resource checkPrompt;

	public CodeReviewServiceImpl(ChatClient chatClient, ObservationRegistry observations,
			@Value("classpath:prompts/review-bugs.st") Resource bugPrompt,
			@Value("classpath:prompts/review-security.st") Resource securityPrompt,
			@Value("classpath:prompts/review-fix.st") Resource fixPrompt,
			@Value("classpath:prompts/review-check.st") Resource checkPrompt) {
		this.chatClient = chatClient;
		this.observations = observations;
		this.bugPrompt = bugPrompt;
		this.securityPrompt = securityPrompt;
		this.fixPrompt = fixPrompt;
		this.checkPrompt = checkPrompt;
	}

	@Override
	public CodeReview review(CodeReviewRequest request) {
		try {
			return runAgents(request.code());
		}
		catch (AiProviderException ex) {
			throw ex;
		}
		catch (RuntimeException ex) {
			throw new AiProviderException(ex);
		}
	}

	private CodeReview runAgents(String code) {
		List<Finding> bugs;
		List<Finding> security;
		// The wrapper tells the new threads which request they belong to, so both appear in its trace
		try (var executor = ContextExecutorService.wrap(Executors.newVirtualThreadPerTaskExecutor(),
				ContextSnapshotFactory.builder().build())) {
			var bugReview = CompletableFuture.supplyAsync(() -> findProblems("bug reviewer", bugPrompt, code), executor);
			var securityReview = CompletableFuture
				.supplyAsync(() -> findProblems("security reviewer", securityPrompt, code), executor);
			bugs = bugReview.join();
			security = securityReview.join();
		}
		if (bugs.isEmpty() && security.isEmpty()) {
			return new CodeReview(bugs, security, null);
		}
		return new CodeReview(bugs, security, writeFix(code, Stream.concat(bugs.stream(), security.stream()).toList()));
	}

	private List<Finding> findProblems(String agent, Resource reviewerPrompt, String code) {
		List<Finding> findings = ask(agent, reviewerPrompt, section("code", code), Findings.class).findings();
		return findings == null ? List.of() : findings;
	}

	private CodeReview.Fix writeFix(String code, List<Finding> findings) {
		String task = section("code", code) + section("findings", describe(findings));
		String fixRequest = task;
		for (int attempt = 1;; attempt++) {
			ProposedFix fix = ask("fixer", fixPrompt, fixRequest, ProposedFix.class);
			FixCheck check = ask("checker", checkPrompt, task + section("fix", fix.code()), FixCheck.class);
			if (check.approved() || attempt == MAX_ATTEMPTS) {
				return new CodeReview.Fix(fix.code(), fix.explanation(), check.approved(),
						check.approved() ? "" : check.feedback(), attempt);
			}
			fixRequest = task + section("previous-fix", fix.code()) + section("feedback", check.feedback());
		}
	}

	/** Records each call under the name of the agent, because all agents use the same model. */
	private <T> T ask(String agent, Resource systemPrompt, String message, Class<T> replyType) {
		T reply = Observation.createNotStarted("devmate.agent", observations)
			.contextualName(agent)
			.lowCardinalityKeyValue("agent", agent)
			.observe(() -> chatClient.prompt()
				.system(systemPrompt)
				.user(message)
				.call()
				.entity(replyType, spec -> spec.useProviderStructuredOutput().validateSchema()));
		if (reply == null) {
			throw new AiProviderException("AI provider returned an empty response");
		}
		return reply;
	}

	private static String describe(List<Finding> findings) {
		return findings.stream()
			.map(finding -> "- " + finding.severity() + ": " + finding.title() + ". " + finding.problem())
			.collect(Collectors.joining("\n"));
	}

	private static String section(String name, String content) {
		return "<" + name + ">\n" + content + "\n</" + name + ">\n";
	}

}
