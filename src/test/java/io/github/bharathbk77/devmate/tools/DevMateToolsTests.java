package io.github.bharathbk77.devmate.tools;

import io.github.bharathbk77.devmate.docs.service.DocumentService;
import io.github.bharathbk77.devmate.tools.service.ToolApprovalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class DevMateToolsTests {

	@Test
	void showsTheWholeEmailBeforeApprovalAndSendsNothing() {
		var approvals = new ToolApprovalService();
		var mailSender = mock(JavaMailSender.class);
		var beans = new StaticListableBeanFactory();
		beans.addBean("mailSender", mailSender);
		var tools = new DevMateTools(mock(DocumentService.class), approvals,
				beans.getBeanProvider(JavaMailSender.class), "me@example.com", "unused");

		tools.sendEmail("someone@example.com", "Hello", "The text of the email");

		assertThat(approvals.consumeCurrentApproval().description()).contains("someone@example.com", "Hello",
				"The text of the email");
		verifyNoInteractions(mailSender);
	}

	@Test
	void remembersWhatHappenedAfterTheClick() {
		var approvals = new ToolApprovalService();
		var approved = approvals.register("test", "works", () -> "Done.");
		var failing = approvals.register("test", "fails", () -> {
			throw new IllegalStateException("smtp details");
		});
		var rejected = approvals.register("test", "unwanted", () -> "Never runs.");
		assertThat(approvals.describeDecisions()).isEmpty();

		approvals.approve(approved.id());
		assertThat(approvals.approve(failing.id()).status()).isEqualTo("FAILED");
		approvals.reject(rejected.id());

		assertThat(approvals.describeDecisions())
			.contains(approved.id() + ": APPROVED. Done.", failing.id() + ": FAILED", rejected.id() + ": REJECTED")
			.doesNotContain("smtp details", "Never runs");
	}

}
