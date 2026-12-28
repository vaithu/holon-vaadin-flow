package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Worker availability as tracked by registration, heartbeats and the health monitor. */
public enum WorkerStatus implements DbEnum {

	ONLINE("online"),
	BUSY("busy"),
	OFFLINE("offline"),
	UNHEALTHY("unhealthy");

	private final String value;

	WorkerStatus(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static WorkerStatus of(String value) {
		return DbEnum.of(WorkerStatus.class, value);
	}
}