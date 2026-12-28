package com.iyensoft.loadtest.instrumentation.memory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.ReentrantLock;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.instrumentation.InstrumentationProperties;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinInstrumentationTest.FakeVaadin;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinSessionTracker;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.server.VaadinSession;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class SessionMemoryEstimatorTest {

	private final MeterRegistry meters = new SimpleMeterRegistry();
	private final VaadinSessionTracker tracker = new VaadinSessionTracker(meters, null);
	private final FakeVaadin vaadin = new FakeVaadin(tracker);
	private final InstrumentationProperties.SessionMemory settings = new InstrumentationProperties().getSessionMemory();
	private final SessionMemoryEstimator estimator = new SessionMemoryEstimator(tracker, settings, Set::of, meters);

	private static VaadinSession session(ReentrantLock lock, int spans) {
		UI ui = new UI();
		Div content = new Div();
		for (int i = 0; i < spans; i++) {
			content.add(new Span("row " + i));
		}
		ui.add(content);
		VaadinSession session = mock(VaadinSession.class);
		when(session.getLockInstance()).thenReturn(lock);
		when(session.getUIs()).thenReturn(List.of(ui));
		return session;
	}

	@Test
	void measuresSampledSessionsUnderTheirLock() throws Exception {
		settings.setSampleSize(10);
		settings.setComponentCountsEnabled(true);
		SessionMemoryEstimator componentEstimator = new SessionMemoryEstimator(tracker, settings, Set::of, meters);
		vaadin.open(session(new ReentrantLock(), 10));
		vaadin.open(session(new ReentrantLock(), 500));

		componentEstimator.sampleOnce();

		assertThat(meters.get("vaadin.session.memory.serialized").summary().count()).isEqualTo(2);
		assertThat(meters.get("vaadin.session.memory.serialized").summary().max()).isGreaterThan(10_000);
		assertThat(meters.get("vaadin.session.memory.samples").tag("result", "measured").counter().count())
				.isEqualTo(2);
		assertThat(meters.get("loadtest.vaadin.ui.component.count").summary().count()).isEqualTo(2);
		assertThat(meters.get("loadtest.vaadin.ui.component.count").summary().max()).isEqualTo(501);
		assertThat(meters.get("loadtest.vaadin.ui.component.count.max").gauge().value()).isEqualTo(501);
		@SuppressWarnings("unchecked")
		Map<String, Object> evidence = (Map<String, Object>) componentEstimator.evidence();
		assertThat(evidence.get("serializedMeanBytes")).isNotNull();
		assertThat(evidence).containsEntry("componentCountSamples", 2L).containsEntry("componentCountMax", 501L);
		assertThat((String) evidence.get("method")).startsWith("estimate");
	}

	@Test
	void skipsBusySessionsInsteadOfWaiting() throws Exception {
		settings.setLockTimeout(Duration.ofMillis(20));
		ReentrantLock lock = new ReentrantLock();
		vaadin.open(session(lock, 1));
		CountDownLatch held = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		Thread holder = new Thread(() -> {
			lock.lock();
			held.countDown();
			try {
				release.await();
			} catch (InterruptedException ignored) {
				Thread.currentThread().interrupt();
			} finally {
				lock.unlock();
			}
		});
		holder.start();
		held.await();
		try {
			estimator.sampleOnce();
		} finally {
			release.countDown();
			holder.join();
		}
		assertThat(meters.get("vaadin.session.memory.samples").tag("result", "busy").counter().count()).isEqualTo(1);
		assertThat(meters.get("vaadin.session.memory.serialized").summary().count()).isZero();
	}

	@Test
	void heapPerSessionUsesIdleBaseline() throws Exception {
		assertThat(estimator.heapPerSession()).isNaN();
		estimator.recordPostGcHeap(100_000_000);
		estimator.recordPostGcHeap(90_000_000);
		for (int i = 0; i < 4; i++) {
			vaadin.open(mock(VaadinSession.class));
		}
		estimator.recordPostGcHeap(130_000_000);

		assertThat(estimator.heapPerSession()).isEqualTo(10_000_000.0);
		assertThat(meters.get("vaadin.session.memory.heap.estimate").gauge().value()).isEqualTo(10_000_000.0);
	}
}
