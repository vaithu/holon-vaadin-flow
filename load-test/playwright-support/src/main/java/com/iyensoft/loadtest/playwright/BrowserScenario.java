package com.iyensoft.loadtest.playwright;

/**
 * A user journey written once with Playwright and used three ways: as a functional JUnit test, to record the HAR
 * the k6 converter turns into a protocol-level script, and as browser load on the platform's browser workers.
 * <p>
 * Implementations need a public no-argument constructor and must not keep state between calls: the browser worker
 * calls {@link #run(BrowserSession)} once per iteration, from several threads at once, each with its own session and
 * fresh browser context. Throwing ends the iteration as failed.
 * </p>
 */
@FunctionalInterface
public interface BrowserScenario {

	void run(BrowserSession session) throws Exception;
}
