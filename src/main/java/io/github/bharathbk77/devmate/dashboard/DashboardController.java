package io.github.bharathbk77.devmate.dashboard;

import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary;
import io.github.bharathbk77.devmate.dashboard.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing a read-only summary of AI usage, timings, and integration status.
 */
@RestController
@RequestMapping("/api/dashboard")
class DashboardController {

	private final DashboardService dashboardService;

	DashboardController(DashboardService dashboardService) {
		this.dashboardService = dashboardService;
	}

	@GetMapping
	DashboardSummary summary() {
		return dashboardService.summary();
	}

}

