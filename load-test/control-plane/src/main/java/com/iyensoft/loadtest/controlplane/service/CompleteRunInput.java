package com.iyensoft.loadtest.controlplane.service;

import com.iyensoft.loadtest.controlplane.domain.RunStatus;

/** Final state reported for a running run: passed, failed or error. */
public record CompleteRunInput(RunStatus status, String reason) {
}
