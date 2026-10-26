package com.holonplatform.einvoicing.api;

import java.util.Optional;

/**
 * Registry of {@link JurisdictionProfile}s, keyed by jurisdiction code. Apps
 * register one profile per jurisdiction they operate in; the engine never
 * ships or assumes any profile itself.
 */
public interface JurisdictionProfileRegistry {

    void register(JurisdictionProfile profile);

    Optional<JurisdictionProfile> find(String jurisdictionCode);
}
