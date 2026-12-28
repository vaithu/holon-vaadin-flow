package com.iyensoft.loadtest.controlplane.service;

/** A scenario to include in a run; a null version means the latest, a null weight means 1. */
public record RunScenarioInput(String scenarioKey, Integer version, Integer weight) {
}
