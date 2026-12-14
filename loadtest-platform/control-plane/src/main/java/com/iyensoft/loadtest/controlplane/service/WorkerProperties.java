package com.iyensoft.loadtest.controlplane.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param heartbeatTimeoutSeconds a worker without a heartbeat for this long is offline and gets no new work
 * @param defaultMaxVus           capacity assumed for a worker that did not declare {@code maxVus}
 * @param startDelaySeconds       once every worker of a run is ready, load begins this many seconds later, so all
 *                                workers learn the start time before it arrives (keep it above their poll interval
 *                                while waiting, 1 second)
 * @param readyTimeoutSeconds     a started run whose workers are not all ready within this time ends in error
 */
@ConfigurationProperties("loadtest.workers")
public record WorkerProperties(@DefaultValue("30") int heartbeatTimeoutSeconds,
		@DefaultValue("500") int defaultMaxVus, @DefaultValue("5") int startDelaySeconds,
		@DefaultValue("180") int readyTimeoutSeconds) {
}
