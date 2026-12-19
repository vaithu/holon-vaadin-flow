package com.iyensoft.loadtest.instrumentation.vaadin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import com.vaadin.flow.server.HandlerHelper;
import com.vaadin.flow.server.HandlerHelper.RequestType;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinRequestInterceptor;
import com.vaadin.flow.server.VaadinResponse;
import com.vaadin.flow.server.VaadinSession;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;

/**
 * Observes every request handled by the Vaadin servlet as {@code vaadin.request}, tagged with the
 * request {@code type}: {@code uidl} (server round trip for UI events), {@code init} (UI bootstrap),
 * {@code heartbeat}, {@code push} (push connection setup/long-polling), {@code webcomponent-resync}
 * or {@code other} (page loads, static resources, uploads). With tracing enabled each observation is
 * a span. Push messages delivered over an open WebSocket are not servlet requests and are not seen.
 */
public class VaadinRequestObserver implements VaadinRequestInterceptor {

	public static final String OBSERVATION = "vaadin.request";

	private static final long serialVersionUID = 1L;
	private static final String OBSERVATION_ATTRIBUTE = VaadinRequestObserver.class.getName() + ".observation";
	private static final String SCOPE_ATTRIBUTE = VaadinRequestObserver.class.getName() + ".scope";
	private static final String START_ATTRIBUTE = VaadinRequestObserver.class.getName() + ".start";
	private static final RequestType[] TYPES = { RequestType.UIDL, RequestType.INIT, RequestType.HEARTBEAT,
			RequestType.PUSH, RequestType.WEBCOMPONENT_RESYNC };

	private final transient ObservationRegistry registry;
	private final transient Map<String, LongAdder> counts = new ConcurrentHashMap<>();
	private final transient Map<String, LongAdder> nanos = new ConcurrentHashMap<>();

	public VaadinRequestObserver(ObservationRegistry registry) {
		this.registry = registry;
	}

	static String type(VaadinRequest request) {
		for (RequestType type : TYPES) {
			if (HandlerHelper.isRequestType(request, type)) {
				return type.getIdentifier();
			}
		}
		return "other";
	}

	@Override
	public void requestStart(VaadinRequest request, VaadinResponse response) {
		String type = type(request);
		counts.computeIfAbsent(type, t -> new LongAdder()).increment();
		request.setAttribute(START_ATTRIBUTE, new long[] { System.nanoTime() });
		Observation observation = Observation.createNotStarted(OBSERVATION, registry)
				.contextualName("vaadin " + type)
				.lowCardinalityKeyValue("type", type)
				.start();
		request.setAttribute(OBSERVATION_ATTRIBUTE, observation);
		request.setAttribute(SCOPE_ATTRIBUTE, observation.openScope());
	}

	@Override
	public void handleException(VaadinRequest request, VaadinResponse response, VaadinSession session,
			Exception exception) {
		if (request.getAttribute(OBSERVATION_ATTRIBUTE) instanceof Observation observation) {
			observation.error(exception);
		}
	}

	@Override
	public void requestEnd(VaadinRequest request, VaadinResponse response, VaadinSession session) {
		if (request.getAttribute(START_ATTRIBUTE) instanceof long[] start) {
			request.removeAttribute(START_ATTRIBUTE);
			nanos.computeIfAbsent(type(request), t -> new LongAdder()).add(System.nanoTime() - start[0]);
		}
		if (request.getAttribute(SCOPE_ATTRIBUTE) instanceof Observation.Scope scope) {
			request.removeAttribute(SCOPE_ATTRIBUTE);
			scope.close();
		}
		if (request.getAttribute(OBSERVATION_ATTRIBUTE) instanceof Observation observation) {
			request.removeAttribute(OBSERVATION_ATTRIBUTE);
			observation.stop();
		}
	}

	/** Requests seen per type since startup. */
	public Map<String, Long> counts() {
		Map<String, Long> result = new LinkedHashMap<>();
		counts.entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(e -> result.put(e.getKey(), e.getValue().sum()));
		return result;
	}

	/**
	 * Server-side processing time per request type since startup, from the request interceptor's start to its end
	 * (excludes network and container queueing), for cross-checking client-measured response times.
	 */
	public Map<String, Double> totalMillis() {
		Map<String, Double> result = new LinkedHashMap<>();
		nanos.entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(e -> result.put(e.getKey(), e.getValue().sum() / 1_000_000.0));
		return result;
	}
}
