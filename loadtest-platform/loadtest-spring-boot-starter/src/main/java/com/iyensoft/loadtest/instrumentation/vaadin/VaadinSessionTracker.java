package com.iyensoft.loadtest.instrumentation.vaadin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinRequestInterceptor;
import com.vaadin.flow.server.VaadinServiceInitListener;
import com.vaadin.flow.server.VaadinSession;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Tracks Vaadin sessions and UIs so a load test can prove, from the server's point of view, that
 * every virtual user created its own session and UI. Publishes {@code vaadin.sessions.*},
 * {@code vaadin.ui.*} and {@code vaadin.session.lifetime}, registers the optional request
 * interceptor and contributes the {@code vaadin} evidence section.
 *
 * <p>Live sessions are held weakly, so tracking never extends a session's lifetime.
 */
public class VaadinSessionTracker implements VaadinServiceInitListener, EvidenceContributor {

	private final AtomicLong activeSessions = new AtomicLong();
	private final AtomicLong activeUis = new AtomicLong();
	private final Counter sessionsCreated;
	private final Counter sessionsDestroyed;
	private final Counter uisCreated;
	private final Timer sessionLifetime;
	private final Map<VaadinSession, Long> sessions = Collections.synchronizedMap(new WeakHashMap<>());
	private final VaadinRequestInterceptor requestInterceptor;

	/** @param requestInterceptor registered with the Vaadin service, or {@code null} */
	public VaadinSessionTracker(MeterRegistry registry, VaadinRequestInterceptor requestInterceptor) {
		this.requestInterceptor = requestInterceptor;
		Gauge.builder("vaadin.sessions.active", activeSessions, AtomicLong::get)
				.description("Open Vaadin sessions").register(registry);
		Gauge.builder("vaadin.ui.active", activeUis, AtomicLong::get)
				.description("Attached Vaadin UIs (browser tabs)").register(registry);
		sessionsCreated = Counter.builder("vaadin.sessions.created").register(registry);
		sessionsDestroyed = Counter.builder("vaadin.sessions.destroyed").register(registry);
		uisCreated = Counter.builder("vaadin.ui.created").register(registry);
		sessionLifetime = Timer.builder("vaadin.session.lifetime")
				.description("Time from Vaadin session creation to destruction").register(registry);
	}

	@Override
	public void serviceInit(ServiceInitEvent event) {
		if (requestInterceptor != null) {
			event.addVaadinRequestInterceptor(requestInterceptor);
		}
		event.getSource().addSessionInitListener(e -> {
			sessionsCreated.increment();
			activeSessions.incrementAndGet();
			sessions.put(e.getSession(), System.nanoTime());
		});
		event.getSource().addSessionDestroyListener(e -> {
			sessionsDestroyed.increment();
			activeSessions.decrementAndGet();
			Long created = sessions.remove(e.getSession());
			if (created != null) {
				sessionLifetime.record(System.nanoTime() - created, TimeUnit.NANOSECONDS);
			}
		});
		event.getSource().addUIInitListener(e -> {
			uisCreated.increment();
			activeUis.incrementAndGet();
			e.getUI().addDetachListener(d -> activeUis.decrementAndGet());
		});
	}

	/** Snapshot of the live sessions (for sampling); never iterate the live map directly. */
	public List<VaadinSession> liveSessions() {
		synchronized (sessions) {
			return new ArrayList<>(sessions.keySet());
		}
	}

	public long activeSessions() {
		return activeSessions.get();
	}

	public long activeUis() {
		return activeUis.get();
	}

	public long sessionsCreated() {
		return (long) sessionsCreated.count();
	}

	public long sessionsDestroyed() {
		return (long) sessionsDestroyed.count();
	}

	public long uisCreated() {
		return (long) uisCreated.count();
	}

	@Override
	public String name() {
		return "vaadin";
	}

	@Override
	public Object evidence() throws Exception {
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("sessionsCreated", sessionsCreated());
		result.put("sessionsDestroyed", sessionsDestroyed());
		result.put("sessionsActive", activeSessions());
		result.put("uisCreated", uisCreated());
		result.put("uisActive", activeUis());
		result.put("sessionLifetimeMeanSeconds",
				sessionLifetime.count() == 0 ? null : sessionLifetime.mean(TimeUnit.MILLISECONDS) / 1000.0);
		if (requestInterceptor instanceof VaadinRequestObserver observer) {
			result.put("requests", observer.counts());
			result.put("requestMillis", observer.totalMillis());
		}
		return result;
	}
}
