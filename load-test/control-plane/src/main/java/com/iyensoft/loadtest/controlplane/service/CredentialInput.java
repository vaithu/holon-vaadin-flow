package com.iyensoft.loadtest.controlplane.service;

/** A secret <em>reference</em> (docker-secret:, env:, file:, vault:), never the secret value. */
public record CredentialInput(String username, String secretRef) {
}
