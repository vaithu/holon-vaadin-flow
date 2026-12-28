package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Deployment stage of an environment; production never allows data-modifying scenarios. */
public enum EnvironmentKind implements DbEnum {

	LOCAL("local"),
	TEST("test"),
	STAGING("staging"),
	PRODUCTION("production");

	private final String value;

	EnvironmentKind(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static EnvironmentKind of(String value) {
		return DbEnum.of(EnvironmentKind.class, value);
	}
}