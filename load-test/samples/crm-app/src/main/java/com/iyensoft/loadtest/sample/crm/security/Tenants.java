package com.iyensoft.loadtest.sample.crm.security;

import java.util.List;
import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The sample's four tenants. Rows and test accounts are assigned round-robin: customer, product and user number
 * {@code n} belong to tenant {@code ((n - 1) % 4) + 1}, so {@code user0001} and {@code Customer 00045} are both
 * {@code acme}. The signed-in user's tenant is carried as a {@code TENANT_<key>} authority and every query filters
 * by it.
 */
public final class Tenants {

	public record Tenant(int id, String key, String name) {
	}

	public static final List<Tenant> ALL = List.of(new Tenant(1, "acme", "Acme Corp"),
			new Tenant(2, "globex", "Globex"), new Tenant(3, "initech", "Initech"),
			new Tenant(4, "umbrella", "Umbrella"));

	static final String AUTHORITY_PREFIX = "TENANT_";

	private Tenants() {
	}

	public static Tenant forNumber(int number) {
		return ALL.get((number - 1) % ALL.size());
	}

	public static String authority(Tenant tenant) {
		return AUTHORITY_PREFIX + tenant.key();
	}

	/** The signed-in user's tenant; fails closed when there is none. */
	public static Tenant current() {
		return currentOptional().orElseThrow(() -> new IllegalStateException("no tenant for the current user"));
	}

	public static Optional<Tenant> currentOptional() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null) {
			return Optional.empty();
		}
		for (GrantedAuthority a : auth.getAuthorities()) {
			String name = a.getAuthority();
			if (name != null && name.startsWith(AUTHORITY_PREFIX)) {
				String key = name.substring(AUTHORITY_PREFIX.length());
				return ALL.stream().filter(t -> t.key().equals(key)).findFirst();
			}
		}
		return Optional.empty();
	}
}
