package com.iyensoft.loadtest.controlplane.service;

import com.iyensoft.loadtest.controlplane.domain.RunWorkerStatus;

import tools.jackson.databind.JsonNode;

/** Progress of one worker's share of a run, with its load-generator health (peak CPU, memory, drops). */
public record RunWorkerUpdate(RunWorkerStatus status, JsonNode health) {
}
