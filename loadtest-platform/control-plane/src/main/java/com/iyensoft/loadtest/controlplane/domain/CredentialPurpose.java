package com.iyensoft.loadtest.controlplane.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** What a stored secret reference is used for; monitoring and business testing use separate credentials. */
public enum CredentialPurpose implements DbEnum {

	TEST_USERS("test-users"),
	APP_DB_MONITORING("app-db-monitoring"),
	APP_DB_DIAGNOSTIC("app-db-diagnostic");

	private final String value;

	CredentialPurpose(String value) {
		this.value = value;
	}

	@JsonValue
	@Override
	public String value() {
		return value;
	}

	@JsonCreator
	public static CredentialPurpose of(String value) {
		return DbEnum.of(CredentialPurpose.class, value);
	}
}