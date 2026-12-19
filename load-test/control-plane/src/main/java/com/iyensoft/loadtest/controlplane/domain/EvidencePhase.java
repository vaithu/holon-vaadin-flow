package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** When server-side evidence was captured relative to the run. */
public enum EvidencePhase implements DbEnum {

	BEFORE("before"),
	AFTER("after");

	private final String value;

	EvidencePhase(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static EvidencePhase of(String value) {
		return DbEnum.of(EvidencePhase.class, value);
	}
}