package com.iyensoft.loadtest.playwright;

import java.util.Map;
import java.util.function.Supplier;

import com.microsoft.playwright.Page;

/** What a {@link BrowserScenario} iteration gets: its page, its identity, its data and its secrets. */
public interface BrowserSession {

	/** A page in a browser context of its own, closed after the iteration. */
	Page page();

	/** Base URL of the application under test, without a trailing slash. */
	String baseUrl();

	/** This browser user's index, 0-based and unique among the browser users of the run. */
	int userIndex();

	/** This iteration's index, 0-based and unique among all browser iterations of the run. */
	long iteration();

	/**
	 * The row of data set {@code name} (a {@code data} entry of the scenario definition) for this iteration, chosen
	 * by the set's partition: {@code per-vu} and {@code per-tenant} by user, {@code per-iteration} and
	 * {@code shared} by iteration.
	 *
	 * @throws IllegalArgumentException if the scenario has no such data set
	 */
	Map<String, String> row(String name);

	/** Whether the scenario has data set {@code name}. */
	boolean hasData(String name);

	/**
	 * A secret declared in the scenario definition's {@code secrets} (e.g. {@code CRM_TEST_PASSWORD}).
	 *
	 * @throws IllegalStateException if it is not available
	 */
	String secret(String env);

	/** Runs and times one named step of the journey; the time is reported per step. */
	<T> T step(String name, Supplier<T> action);

	default void step(String name, Runnable action) {
		step(name, () -> {
			action.run();
			return null;
		});
	}

	/**
	 * Waits until every Vaadin Flow client on the page has finished its server round trips, and fails if Vaadin
	 * shows a system error (e.g. session expired, internal error).
	 */
	void waitForVaadin();
}
