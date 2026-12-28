package com.iyensoft.loadtest.playwright;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.HarContentPolicy;
import com.microsoft.playwright.options.HarMode;

/**
 * Turns a plain Playwright JUnit test into a recordable load-test scenario.
 * <p>
 * When the {@value #HAR_DIR_PROPERTY} system property is set, browser contexts created through this
 * class record a full HAR file (including response bodies, which the Vaadin converter needs to
 * correlate session state). Otherwise a plain context is created, so the same test runs unchanged
 * as a functional E2E test.
 * <p>
 * This is an open-source equivalent of the commercially licensed {@code PlaywrightHelper} shipped
 * in Vaadin's {@code testbench-loadtest-support}.
 */
public final class LoadTestRecording {

	/** Directory where HAR files are written. Recording is enabled only when this is set. */
	public static final String HAR_DIR_PROPERTY = "loadtest.harDir";
	/** Base URL of the application under test, e.g. {@code http://localhost:8080}. */
	public static final String BASE_URL_PROPERTY = "loadtest.baseUrl";
	/** Browser channel: {@code chromium} (Playwright-managed), {@code msedge} or {@code chrome}. */
	public static final String BROWSER_CHANNEL_PROPERTY = "loadtest.browserChannel";
	/** Set to {@code false} to watch the browser. */
	public static final String HEADLESS_PROPERTY = "loadtest.headless";

	private static final String DEFAULT_BASE_URL = "http://localhost:8080";

	private LoadTestRecording() {
	}

	public static boolean isRecording() {
		return harDirectory().isPresent();
	}

	public static Optional<Path> harDirectory() {
		String dir = System.getProperty(HAR_DIR_PROPERTY);
		return dir == null || dir.isBlank() ? Optional.empty() : Optional.of(Path.of(dir));
	}

	public static String baseUrl() {
		String url = System.getProperty(BASE_URL_PROPERTY, System.getenv("LOADTEST_BASE_URL"));
		url = url == null || url.isBlank() ? DEFAULT_BASE_URL : url;
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

	/**
	 * Launches a browser honouring {@value #BROWSER_CHANNEL_PROPERTY} and {@value #HEADLESS_PROPERTY}.
	 * Using an installed channel such as {@code msedge} avoids downloading Playwright's browsers,
	 * which corporate networks often block.
	 */
	public static Browser launchBrowser(Playwright playwright) {
		BrowserType.LaunchOptions options = new BrowserType.LaunchOptions()
				.setHeadless(Boolean.parseBoolean(System.getProperty(HEADLESS_PROPERTY, "true")));
		String channel = System.getProperty(BROWSER_CHANNEL_PROPERTY, "chromium").toLowerCase(Locale.ROOT);
		if (!"chromium".equals(channel)) {
			options.setChannel(channel);
		}
		return playwright.chromium().launch(options);
	}

	public static BrowserContext createBrowserContext(Browser browser, String scenarioName) {
		return createBrowserContext(browser, scenarioName, new Browser.NewContextOptions());
	}

	/**
	 * Creates a browser context; enables full HAR recording to {@code <harDir>/<scenario-name>.har}
	 * when recording is active. The HAR is written when the context is closed.
	 */
	public static BrowserContext createBrowserContext(Browser browser, String scenarioName,
			Browser.NewContextOptions options) {
		Objects.requireNonNull(browser, "browser");
		Objects.requireNonNull(options, "options");
		Optional<Path> dir = harDirectory();
		if (dir.isPresent()) {
			try {
				Files.createDirectories(dir.get());
			} catch (java.io.IOException e) {
				throw new IllegalStateException("Cannot create HAR directory " + dir.get(), e);
			}
			options.setRecordHarPath(dir.get().resolve(scenarioFileName(scenarioName) + ".har"))
					.setRecordHarMode(HarMode.FULL)
					.setRecordHarContent(HarContentPolicy.EMBED);
		}
		return browser.newContext(options);
	}

	static String scenarioFileName(String scenarioName) {
		Objects.requireNonNull(scenarioName, "scenarioName");
		String name = scenarioName.replaceAll("([a-z0-9])([A-Z])", "$1-$2")
				.replaceAll("[^A-Za-z0-9-]+", "-")
				.toLowerCase(Locale.ROOT)
				.replaceAll("^-+|-+$", "");
		if (name.isEmpty()) {
			throw new IllegalArgumentException("Invalid scenario name: " + scenarioName);
		}
		return name;
	}
}
