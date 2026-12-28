package com.iyensoft.loadtest.controlplane.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.definition.SecretScanner;
import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.CredentialPurpose;
import com.iyensoft.loadtest.controlplane.domain.CredentialRef;
import com.iyensoft.loadtest.controlplane.domain.Environment;
import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.Tenant;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.store.ApplicationStore;

/** Application registration and environment configuration (spec section 16, Phase 3). */
@Service
@Transactional
public class ApplicationService {

	private final ApplicationStore store;

	public ApplicationService(ApplicationStore store) {
		this.store = store;
	}

	@Transactional(readOnly = true)
	public List<Application> list() {
		return store.findAll();
	}

	@Transactional(readOnly = true)
	public Application get(String key) {
		return store.findByKey(key).orElseThrow(() -> new NotFoundException("application '" + key + "' not found"));
	}

	public Application create(ApplicationInput in) {
		validate(in, true);
		if (store.findByKey(in.key()).isPresent()) {
			throw new ConflictException("application '" + in.key() + "' already exists");
		}
		return store.insert(in);
	}

	public Application update(String key, ApplicationInput in) {
		Application existing = get(key);
		validate(in, false);
		requireSameKey(key, in.key());
		return store.update(existing.id(), in);
	}

	public void delete(String key) {
		Application app = get(key);
		try {
			store.delete(app.id());
		} catch (org.springframework.dao.DataIntegrityViolationException e) {
			throw new ConflictException("application '" + key + "' has test runs; it cannot be deleted");
		}
	}

	private static void validate(ApplicationInput in, boolean create) {
		List<String> errors = new ArrayList<>();
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		if (create) {
			Inputs.key("key", in.key(), errors);
		}
		Inputs.text("name", in.name(), 200, errors);
		Inputs.optText("vaadinVersion", in.vaadinVersion(), 32, errors);
		Inputs.optText("springBootVersion", in.springBootVersion(), 32, errors);
		Inputs.optText("javaVersion", in.javaVersion(), 32, errors);
		ValidationException.throwIfAny(errors);
	}

	// ------------------------------------------------------------------ environments

	@Transactional(readOnly = true)
	public List<Environment> environments(String appKey) {
		return store.findEnvironments(get(appKey).id());
	}

	@Transactional(readOnly = true)
	public Environment environment(String appKey, String envKey) {
		return store.findEnvironment(get(appKey).id(), envKey).orElseThrow(
				() -> new NotFoundException("environment '" + envKey + "' not found in application '" + appKey + "'"));
	}

	public Environment createEnvironment(String appKey, EnvironmentInput in) {
		Application app = get(appKey);
		validate(in, true);
		if (store.findEnvironment(app.id(), in.key()).isPresent()) {
			throw new ConflictException("environment '" + in.key() + "' already exists");
		}
		return store.insertEnvironment(app.id(), in);
	}

	public Environment updateEnvironment(String appKey, String envKey, EnvironmentInput in) {
		Environment env = environment(appKey, envKey);
		validate(in, false);
		requireSameKey(envKey, in.key());
		return store.updateEnvironment(env.id(), in);
	}

	public void deleteEnvironment(String appKey, String envKey) {
		Environment env = environment(appKey, envKey);
		try {
			store.deleteEnvironment(env.id());
		} catch (org.springframework.dao.DataIntegrityViolationException e) {
			throw new ConflictException("environment '" + envKey + "' has test runs; it cannot be deleted");
		}
	}

	private static void validate(EnvironmentInput in, boolean create) {
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		List<String> errors = new ArrayList<>();
		if (create) {
			Inputs.key("key", in.key(), errors);
		}
		Inputs.text("name", in.name(), 200, errors);
		Inputs.required("kind", in.kind(), errors);
		Inputs.httpUrl("baseUrl", in.baseUrl(), true, errors);
		Inputs.httpUrl("evidenceUrl", in.evidenceUrl(), false, errors);
		Inputs.httpUrl("metricsUrl", in.metricsUrl(), false, errors);
		if (in.kind() == EnvironmentKind.PRODUCTION && in.allowDestructive()) {
			errors.add("allowDestructive cannot be enabled for a production environment");
		}
		ValidationException.throwIfAny(errors);
	}

	// ------------------------------------------------------------------ credentials

	@Transactional(readOnly = true)
	public List<CredentialRef> credentials(String appKey, String envKey) {
		return store.findCredentials(environment(appKey, envKey).id());
	}

	/** Stores only a reference to where the secret lives; a plain value is rejected (spec section 13). */
	public CredentialRef putCredential(String appKey, String envKey, CredentialPurpose purpose, CredentialInput in) {
		Environment env = environment(appKey, envKey);
		List<String> errors = new ArrayList<>();
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		Inputs.optText("username", in.username(), 200, errors);
		if (in.secretRef() == null || !SecretScanner.SECRET_REF.matcher(in.secretRef()).matches()
				|| in.secretRef().length() > 300) {
			errors.add("secretRef must be a reference such as docker-secret:name, env:NAME, file:/path or "
					+ "vault:path; secret values are never stored");
		}
		ValidationException.throwIfAny(errors);
		return store.upsertCredential(env.id(), purpose, in);
	}

	public void deleteCredential(String appKey, String envKey, CredentialPurpose purpose) {
		if (store.deleteCredential(environment(appKey, envKey).id(), purpose) == 0) {
			throw new NotFoundException("credential '" + purpose.value() + "' not found");
		}
	}

	// ------------------------------------------------------------------ tenants

	@Transactional(readOnly = true)
	public List<Tenant> tenants(String appKey, String envKey) {
		return store.findTenants(environment(appKey, envKey).id());
	}

	public Tenant putTenant(String appKey, String envKey, TenantInput in) {
		Environment env = environment(appKey, envKey);
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		List<String> errors = new ArrayList<>();
		Inputs.key("key", in.key(), errors);
		Inputs.text("name", in.name(), 200, errors);
		if (in.userCount() < 0) {
			errors.add("userCount must be zero or more");
		}
		ValidationException.throwIfAny(errors);
		return store.upsertTenant(env.id(), in);
	}

	public void deleteTenant(String appKey, String envKey, String tenantKey) {
		if (store.deleteTenant(environment(appKey, envKey).id(), tenantKey) == 0) {
			throw new NotFoundException("tenant '" + tenantKey + "' not found");
		}
	}

	static void requireSameKey(String pathKey, String bodyKey) {
		if (bodyKey != null && !bodyKey.equals(pathKey)) {
			throw new ValidationException("key cannot be changed (path '" + pathKey + "', body '" + bodyKey + "')");
		}
	}
}
