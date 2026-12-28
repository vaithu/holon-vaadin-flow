package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Workload profile category (spec section 10). */
public enum ProfileKind implements DbEnum {

	SMOKE("smoke"),
	LOAD("load"),
	STRESS("stress"),
	SPIKE("spike"),
	SOAK("soak"),
	CUSTOM("custom");

	private final String value;

	ProfileKind(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static ProfileKind of(String value) {
		return DbEnum.of(ProfileKind.class, value);
	}
}