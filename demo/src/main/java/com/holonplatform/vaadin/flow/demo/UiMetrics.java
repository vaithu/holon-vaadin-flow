package com.holonplatform.vaadin.flow.demo;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Exports the number of live UIs (browser tabs) as {@code vaadin.ui.active}. Capacity is bound by live UIs and
 * sessions, not by users, so this is the number to size memory against.
 */
@Component
public class UiMetrics implements VaadinServiceInitListener {

	private static final long serialVersionUID = 1L;

	private final transient AtomicInteger active = new AtomicInteger();

	public UiMetrics(MeterRegistry registry) {
		Gauge.builder("vaadin.ui.active", active, AtomicInteger::get).description("Live Vaadin UIs").register(registry);
	}

	@Override
	public void serviceInit(ServiceInitEvent event) {
		event.getSource().addUIInitListener(e -> {
			active.incrementAndGet();
			e.getUI().addDetachListener(d -> active.decrementAndGet());
		});
	}

}
