package com.iyensoft.loadtest.instrumentation.vaadin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.SessionDestroyEvent;
import com.vaadin.flow.server.SessionDestroyListener;
import com.vaadin.flow.server.SessionInitEvent;
import com.vaadin.flow.server.SessionInitListener;
import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinRequestInterceptor;
import com.vaadin.flow.server.VaadinResponse;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinSession;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.observation.DefaultMeterObservationHandler;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;

public class VaadinInstrumentationTest {

	/** Fires Vaadin session events into a tracker the way the Vaadin service would. */
	public static final class FakeVaadin {
		public final VaadinService service = mock(VaadinService.class);
		public final ServiceInitEvent initEvent = mock(ServiceInitEvent.class);
		private final SessionInitListener init;
		private final SessionDestroyListener destroy;

		public FakeVaadin(VaadinSessionTracker tracker) {
			when(initEvent.getSource()).thenReturn(service);
			tracker.serviceInit(initEvent);
			ArgumentCaptor<SessionInitListener> i = ArgumentCaptor.forClass(SessionInitListener.class);
			ArgumentCaptor<SessionDestroyListener> d = ArgumentCaptor.forClass(SessionDestroyListener.class);
			verify(service).addSessionInitListener(i.capture());
			verify(service).addSessionDestroyListener(d.capture());
			init = i.getValue();
			destroy = d.getValue();
		}

		public void open(VaadinSession session) throws Exception {
			init.sessionInit(new SessionInitEvent(service, session, mock(VaadinRequest.class)));
		}

		public void close(VaadinSession session) {
			destroy.sessionDestroy(new SessionDestroyEvent(service, session));
		}
	}

	static VaadinRequest request(String type) {
		VaadinRequest request = mock(VaadinRequest.class);
		Map<String, Object> attributes = new HashMap<>();
		when(request.getParameter("v-r")).thenReturn(type);
		doAnswer(a -> attributes.put(a.getArgument(0), a.getArgument(1))).when(request).setAttribute(anyString(), any());
		doAnswer(a -> attributes.get(a.<String>getArgument(0))).when(request).getAttribute(anyString());
		doAnswer(a -> attributes.remove(a.<String>getArgument(0))).when(request).removeAttribute(anyString());
		return request;
	}

	@Test
	void tracksSessionsAndLifetimeAndRegistersInterceptor() throws Exception {
		MeterRegistry meters = new SimpleMeterRegistry();
		VaadinRequestObserver observer = new VaadinRequestObserver(ObservationRegistry.NOOP);
		VaadinSessionTracker tracker = new VaadinSessionTracker(meters, observer);
		FakeVaadin vaadin = new FakeVaadin(tracker);
		verify(vaadin.initEvent).addVaadinRequestInterceptor(observer);

		VaadinSession a = mock(VaadinSession.class);
		VaadinSession b = mock(VaadinSession.class);
		vaadin.open(a);
		vaadin.open(b);
		assertThat(tracker.liveSessions()).containsExactlyInAnyOrder(a, b);
		assertThat(meters.get("vaadin.sessions.active").gauge().value()).isEqualTo(2);

		vaadin.close(a);
		assertThat(tracker.liveSessions()).containsExactly(b);
		assertThat(tracker.sessionsCreated()).isEqualTo(2);
		assertThat(tracker.sessionsDestroyed()).isEqualTo(1);
		assertThat(meters.get("vaadin.session.lifetime").timer().count()).isEqualTo(1);

		@SuppressWarnings("unchecked")
		Map<String, Object> evidence = (Map<String, Object>) tracker.evidence();
		assertThat(evidence).containsEntry("sessionsCreated", 2L).containsEntry("sessionsActive", 1L)
				.containsKey("requests");
	}

	@Test
	void observesRequestsByTypeAndOutcome() {
		MeterRegistry meters = new SimpleMeterRegistry();
		ObservationRegistry observations = ObservationRegistry.create();
		observations.observationConfig().observationHandler(new DefaultMeterObservationHandler(meters));
		VaadinRequestInterceptor observer = new VaadinRequestObserver(observations);
		VaadinResponse response = mock(VaadinResponse.class);

		for (String type : new String[] { "uidl", "uidl", "init", "heartbeat", null }) {
			VaadinRequest request = request(type);
			observer.requestStart(request, response);
			observer.requestEnd(request, response, null);
		}
		VaadinRequest failing = request("uidl");
		observer.requestStart(failing, response);
		observer.handleException(failing, response, null, new IllegalStateException("boom"));
		observer.requestEnd(failing, response, null);

		assertThat(meters.get(VaadinRequestObserver.OBSERVATION).tag("type", "uidl").tag("error", "none").timer()
				.count()).isEqualTo(2);
		assertThat(meters.get(VaadinRequestObserver.OBSERVATION).tag("type", "uidl")
				.tag("error", "IllegalStateException").timer().count()).isEqualTo(1);
		assertThat(meters.get(VaadinRequestObserver.OBSERVATION).tag("type", "init").timer().count()).isEqualTo(1);
		assertThat(meters.get(VaadinRequestObserver.OBSERVATION).tag("type", "other").timer()
				.totalTime(TimeUnit.NANOSECONDS)).isPositive();
		assertThat(((VaadinRequestObserver) observer).counts()).containsEntry("uidl", 3L)
				.containsEntry("heartbeat", 1L).containsEntry("other", 1L);
		assertThat(((VaadinRequestObserver) observer).totalMillis()).containsKeys("uidl", "init", "heartbeat", "other")
				.allSatisfy((type, millis) -> assertThat(millis).isNotNegative());
	}
}
