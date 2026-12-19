package com.iyensoft.loadtest.controlplane.service;

import com.iyensoft.loadtest.controlplane.domain.ProfileKind;

import tools.jackson.databind.JsonNode;

public record ProfileInput(String key, String name, ProfileKind kind, JsonNode definition) {
}
