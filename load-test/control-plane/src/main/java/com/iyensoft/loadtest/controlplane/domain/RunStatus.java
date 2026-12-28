package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Test run lifecycle: pending, then running, then exactly one terminal state. */
public enum RunStatus implements DbEnum {

	PENDING("pending"),
	RUNNING("running"),
	PASSED("passed"),
	FAILED("failed"),
	ABORTED("aborted"),
	ERROR("error");

	private final String value;

	RunStatus(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static RunStatus of(String value) {
		return DbEnum.of(RunStatus.class, value);
	}

	public boolean terminal() {
		return this != PENDING && this != RUNNING;
	}
}