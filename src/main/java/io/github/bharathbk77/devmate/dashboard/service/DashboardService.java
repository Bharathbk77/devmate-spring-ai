package io.github.bharathbk77.devmate.dashboard.service;

import io.github.bharathbk77.devmate.dashboard.dto.DashboardSummary;

/**
 * Service contract for reading live DevMate usage and status for the dashboard.
 */
public interface DashboardService {

	DashboardSummary summary();

}

