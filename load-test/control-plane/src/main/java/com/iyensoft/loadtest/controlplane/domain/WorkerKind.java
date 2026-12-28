package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Load worker type; also the engine a scenario needs. */
public enum WorkerKind implements DbEnum {

	K6("k6"),
	PLAYWRIGHT("playwright");

	private final String value;

	WorkerKind(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static WorkerKind of(String value) {
		return DbEnum.of(WorkerKind.class, value);
	}
}