package com.iyensoft.loadtest.controlplane.service;

/** Create or update an application under test; {@code key} is immutable after creation. */
public record ApplicationInput(String key, String name, String description, String vaadinVersion,
		String springBootVersion, String javaVersion) {
}
