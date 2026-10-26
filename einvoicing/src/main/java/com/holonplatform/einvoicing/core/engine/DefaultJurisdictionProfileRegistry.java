package com.holonplatform.einvoicing.core.engine;

import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.JurisdictionProfileRegistry;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory {@link JurisdictionProfileRegistry}. */
public class DefaultJurisdictionProfileRegistry implements JurisdictionProfileRegistry {

    private final Map<String, JurisdictionProfile> profiles = new ConcurrentHashMap<>();

    @Override
    public void register(JurisdictionProfile profile) {
        if (profile == null || profile.jurisdictionCode() == null || profile.jurisdictionCode().isBlank()) {
            throw new IllegalArgumentException("profile and profile.jurisdictionCode must be set");
        }
        profiles.put(profile.jurisdictionCode(), profile);
    }

    @Override
    public Optional<JurisdictionProfile> find(String jurisdictionCode) {
        return Optional.ofNullable(profiles.get(jurisdictionCode));
    }
}
