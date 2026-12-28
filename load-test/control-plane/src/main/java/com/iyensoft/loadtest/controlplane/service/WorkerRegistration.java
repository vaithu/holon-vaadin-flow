package com.iyensoft.loadtest.controlplane.service;

import com.iyensoft.loadtest.controlplane.domain.WorkerKind;

import tools.jackson.databind.JsonNode;

/** Sent by a worker at start-up; registering again under the same name updates the record. */
public record WorkerRegistration(String name, WorkerKind kind, String host, String toolVersion, Integer maxVus,
		JsonNode labels) {
}
