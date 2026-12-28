package com.iyensoft.loadtest.controlplane.service;

/** Scenario metadata; {@code modifiesData} defaults to true so write scenarios are refused unless allowed. */
public record ScenarioInput(String key, String name, String description, Boolean modifiesData) {
}
