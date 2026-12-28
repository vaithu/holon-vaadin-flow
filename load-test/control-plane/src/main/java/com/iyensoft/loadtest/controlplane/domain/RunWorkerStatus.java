package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** Status of one worker's share of a run. */
public enum RunWorkerStatus implements DbEnum {

	ASSIGNED("assigned"),
	/** Prepared and waiting for the coordinated start. */
	READY("ready"),
	RUNNING("running"),
	FINISHED("finished"),
	FAILED("failed");

	private final String value;

	RunWorkerStatus(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	/** Finished and failed shares no longer apply load. */
	public boolean terminal() {
		return this == FINISHED || this == FAILED;
	}

	@JsonCreator
	public static RunWorkerStatus of(String value) {
		return DbEnum.of(RunWorkerStatus.class, value);
	}
}