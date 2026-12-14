package com.iyensoft.loadtest.controlplane.api;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.CredentialPurpose;
import com.iyensoft.loadtest.controlplane.domain.CredentialRef;
import com.iyensoft.loadtest.controlplane.domain.Environment;
import com.iyensoft.loadtest.controlplane.domain.Tenant;
import com.iyensoft.loadtest.controlplane.service.ApplicationInput;
import com.iyensoft.loadtest.controlplane.service.ApplicationService;
import com.iyensoft.loadtest.controlplane.service.CredentialInput;
import com.iyensoft.loadtest.controlplane.service.EnvironmentInput;
import com.iyensoft.loadtest.controlplane.service.TenantInput;

@RestController
@RequestMapping("/api/v1/applications")
class ApplicationController {

	private final ApplicationService service;

	ApplicationController(ApplicationService service) {
		this.service = service;
	}

	@GetMapping
	List<Application> list() {
		return service.list();
	}

	@PostMapping
	ResponseEntity<Application> create(@RequestBody ApplicationInput in) {
		Application app = service.create(in);
		return ResponseEntity.created(URI.create("/api/v1/applications/" + app.key())).body(app);
	}

	@GetMapping("/{appKey}")
	Application get(@PathVariable("appKey") String appKey) {
		return service.get(appKey);
	}

	@PutMapping("/{appKey}")
	Application update(@PathVariable("appKey") String appKey, @RequestBody ApplicationInput in) {
		return service.update(appKey, in);
	}

	@DeleteMapping("/{appKey}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable("appKey") String appKey) {
		service.delete(appKey);
	}

	// ------------------------------------------------------------------ environments

	@GetMapping("/{appKey}/environments")
	List<Environment> environments(@PathVariable("appKey") String appKey) {
		return service.environments(appKey);
	}

	@PostMapping("/{appKey}/environments")
	ResponseEntity<Environment> createEnvironment(@PathVariable("appKey") String appKey,
			@RequestBody EnvironmentInput in) {
		Environment env = service.createEnvironment(appKey, in);
		return ResponseEntity.created(URI.create("/api/v1/applications/" + appKey + "/environments/" + env.key()))
				.body(env);
	}

	@GetMapping("/{appKey}/environments/{envKey}")
	Environment environment(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey) {
		return service.environment(appKey, envKey);
	}

	@PutMapping("/{appKey}/environments/{envKey}")
	Environment updateEnvironment(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey,
			@RequestBody EnvironmentInput in) {
		return service.updateEnvironment(appKey, envKey, in);
	}

	@DeleteMapping("/{appKey}/environments/{envKey}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteEnvironment(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey) {
		service.deleteEnvironment(appKey, envKey);
	}

	// ------------------------------------------------------------------ credentials (references only)

	@GetMapping("/{appKey}/environments/{envKey}/credentials")
	List<CredentialRef> credentials(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey) {
		return service.credentials(appKey, envKey);
	}

	@PutMapping("/{appKey}/environments/{envKey}/credentials/{purpose}")
	CredentialRef putCredential(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey,
			@PathVariable("purpose") String purpose, @RequestBody CredentialInput in) {
		return service.putCredential(appKey, envKey, CredentialPurpose.of(purpose), in);
	}

	@DeleteMapping("/{appKey}/environments/{envKey}/credentials/{purpose}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteCredential(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey,
			@PathVariable("purpose") String purpose) {
		service.deleteCredential(appKey, envKey, CredentialPurpose.of(purpose));
	}

	// ------------------------------------------------------------------ tenants

	@GetMapping("/{appKey}/environments/{envKey}/tenants")
	List<Tenant> tenants(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey) {
		return service.tenants(appKey, envKey);
	}

	@PutMapping("/{appKey}/environments/{envKey}/tenants/{tenantKey}")
	Tenant putTenant(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey,
			@PathVariable("tenantKey") String tenantKey, @RequestBody TenantInput in) {
		TenantInput keyed = in == null ? null : new TenantInput(tenantKey, in.name(), in.userCount());
		if (in != null && in.key() != null && !in.key().equals(tenantKey)) {
			throw new com.iyensoft.loadtest.controlplane.domain.ValidationException(
					"key in body must match the path");
		}
		return service.putTenant(appKey, envKey, keyed);
	}

	@DeleteMapping("/{appKey}/environments/{envKey}/tenants/{tenantKey}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteTenant(@PathVariable("appKey") String appKey, @PathVariable("envKey") String envKey,
			@PathVariable("tenantKey") String tenantKey) {
		service.deleteTenant(appKey, envKey, tenantKey);
	}
}
