package com.iyensoft.loadtest.controlplane.report;

/**
 * Report generation settings.
 *
 * @param targetUsers concurrent users the application is sized for; used to project measured per-session memory
 * @param regressionTolerance relative change (e.g. {@code 0.10}) beyond which a worse value counts as a regression
 */
public record ReportOptions(int targetUsers, double regressionTolerance) {

	public static final ReportOptions DEFAULTS = new ReportOptions(10_000, 0.10);

	public ReportOptions {
		if (targetUsers < 1) {
			throw new IllegalArgumentException("targetUsers must be positive");
		}
		if (!(regressionTolerance > 0 && regressionTolerance < 10)) {
			throw new IllegalArgumentException("regressionTolerance must be in (0, 10)");
		}
	}
}
