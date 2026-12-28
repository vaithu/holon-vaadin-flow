package com.iyensoft.loadtest.playwright;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.options.Timing;

/**
 * Collects what a real browser sees during one iteration: navigation timing (time to first byte,
 * DOMContentLoaded, load), first and largest contentful paint, Vaadin server round trips (UIDL requests), the
 * JavaScript heap, console errors, uncaught page errors, failed requests and 5xx responses.
 * <p>
 * Attach it to a fresh context before opening pages. Like Playwright itself, a probe belongs to the thread that
 * drives its context: events are delivered while that thread calls Playwright.
 * </p>
 */
public final class PageProbe {

	static final String BINDING = "__loadtestProbe";
	static final int MAX_ERROR_SAMPLES = 5;

	/** Reports paint and navigation timing of every document the context loads. */
	static final String INIT_SCRIPT = """
			(() => {
			  if (window.__loadtestProbeInstalled) { return; }
			  window.__loadtestProbeInstalled = true;
			  const report = (...args) => { try { if (window.%1$s) { window.%1$s(...args); } } catch (e) { } };
			  const doc = Math.random().toString(36).slice(2) + Date.now().toString(36);
			  try {
			    new PerformanceObserver(list => {
			      for (const e of list.getEntries()) {
			        if (e.name === 'first-contentful-paint') { report('fcp', doc, e.startTime); }
			      }
			    }).observe({ type: 'paint', buffered: true });
			    new PerformanceObserver(list => {
			      const entries = list.getEntries();
			      if (entries.length) { report('lcp', doc, entries[entries.length - 1].startTime); }
			    }).observe({ type: 'largest-contentful-paint', buffered: true });
			  } catch (e) { }
			  addEventListener('load', () => setTimeout(() => {
			    const n = performance.getEntriesByType('navigation')[0];
			    if (n) { report('nav', doc, n.responseStart, n.domContentLoadedEventEnd, n.loadEventEnd); }
			  }, 0));
			})();""".formatted(BINDING);

	static final String JS_HEAP = "() => (performance.memory ? performance.memory.usedJSHeapSize : -1)";

	/** Everything observed so far. Times are milliseconds; the heap is bytes (empty if the browser has no API). */
	public record Snapshot(List<Double> ttfb, List<Double> domContentLoaded, List<Double> load, List<Double> fcp,
			List<Double> lcp, List<Double> vaadinRoundTrips, OptionalDouble jsHeapUsed, int consoleErrors,
			int pageErrors, int failedRequests, List<String> errorSamples) {
	}

	private final List<Double> ttfb = new ArrayList<>();
	private final List<Double> domContentLoaded = new ArrayList<>();
	private final List<Double> load = new ArrayList<>();
	private final List<Double> fcp = new ArrayList<>();
	/** The largest contentful paint of a document is the last candidate reported for it. */
	private final Map<String, Double> lcpByDocument = new LinkedHashMap<>();
	private final List<Double> vaadinRoundTrips = new ArrayList<>();
	private final List<String> errorSamples = new ArrayList<>();
	private int consoleErrors;
	private int pageErrors;
	private int failedRequests;
	private OptionalDouble jsHeapUsed = OptionalDouble.empty();

	private PageProbe() {
	}

	public static PageProbe attach(BrowserContext context) {
		PageProbe probe = new PageProbe();
		context.exposeFunction(BINDING, args -> {
			probe.report(args);
			return null;
		});
		context.addInitScript(INIT_SCRIPT);
		context.onConsoleMessage(m -> {
			if ("error".equals(m.type())) {
				probe.error("console", m.text());
			}
		});
		context.onPage(page -> page.onPageError(e -> probe.pageError(e)));
		context.onRequestFinished(probe::requestFinished);
		context.onRequestFailed(r -> {
			String failure = r.failure();
			// navigations abort the requests of the page they leave; that is not an application failure
			if (failure == null || !failure.contains("ERR_ABORTED")) {
				probe.failedRequest(r.method() + " " + path(r.url()) + ": " + failure);
			}
		});
		context.onResponse(r -> {
			if (r.status() >= 500) {
				probe.failedRequest(r.request().method() + " " + path(r.url()) + " -> " + r.status());
			}
		});
		return probe;
	}

	/** Samples the page's JavaScript heap (Chromium-based browsers); call before the context closes. */
	public synchronized void sampleHeap(Page page) {
		Object value = page.evaluate(JS_HEAP);
		if (value instanceof Number n && n.doubleValue() >= 0) {
			jsHeapUsed = OptionalDouble.of(n.doubleValue());
		}
	}

	public synchronized Snapshot snapshot() {
		return new Snapshot(List.copyOf(ttfb), List.copyOf(domContentLoaded), List.copyOf(load), List.copyOf(fcp),
				List.copyOf(lcpByDocument.values()), List.copyOf(vaadinRoundTrips), jsHeapUsed, consoleErrors,
				pageErrors, failedRequests, List.copyOf(errorSamples));
	}

	synchronized void report(Object[] args) {
		if (args == null || args.length < 3 || !(args[0] instanceof String type)) {
			return;
		}
		String doc = String.valueOf(args[1]);
		switch (type) {
			case "fcp" -> add(fcp, args[2]);
			case "lcp" -> {
				if (args[2] instanceof Number n) {
					lcpByDocument.put(doc, n.doubleValue());
				}
			}
			case "nav" -> {
				if (args.length >= 5) {
					add(ttfb, args[2]);
					add(domContentLoaded, args[3]);
					add(load, args[4]);
				}
			}
			default -> {
			}
		}
	}

	synchronized void requestFinished(Request request) {
		if (!request.url().contains("v-r=uidl")) {
			return;
		}
		Timing timing = request.timing();
		if (timing != null && timing.responseEnd >= 0) {
			vaadinRoundTrips.add(timing.responseEnd);
		}
	}

	synchronized void error(String kind, String text) {
		consoleErrors++;
		sample(kind + ": " + text);
	}

	synchronized void pageError(String text) {
		pageErrors++;
		sample("page error: " + text);
	}

	synchronized void failedRequest(String text) {
		failedRequests++;
		sample("request: " + text);
	}

	private void sample(String text) {
		if (errorSamples.size() < MAX_ERROR_SAMPLES) {
			errorSamples.add(text.length() > 300 ? text.substring(0, 300) + "..." : text);
		}
	}

	private static void add(List<Double> list, Object value) {
		if (value instanceof Number n && n.doubleValue() >= 0) {
			list.add(n.doubleValue());
		}
	}

	/** Query strings may carry tokens; only the path is kept. */
	static String path(String url) {
		int q = url.indexOf('?');
		return q < 0 ? url : url.substring(0, q);
	}
}
