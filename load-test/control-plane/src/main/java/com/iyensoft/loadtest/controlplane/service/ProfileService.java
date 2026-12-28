package com.iyensoft.loadtest.controlplane.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.definition.WorkloadDefinitionValidator;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.domain.WorkloadProfile;
import com.iyensoft.loadtest.controlplane.store.ProfileStore;

/** Test (workload) profiles; built-in profiles are read-only templates. */
@Service
@Transactional
public class ProfileService {

	private final ProfileStore store;

	public ProfileService(ProfileStore store) {
		this.store = store;
	}

	@Transactional(readOnly = true)
	public List<WorkloadProfile> list() {
		return store.findAll();
	}

	@Transactional(readOnly = true)
	public WorkloadProfile get(String key) {
		return store.findByKey(key).orElseThrow(() -> new NotFoundException("profile '" + key + "' not found"));
	}

	public WorkloadProfile create(ProfileInput in) {
		validate(in, true);
		if (store.findByKey(in.key()).isPresent()) {
			throw new ConflictException("profile '" + in.key() + "' already exists");
		}
		return store.insert(in, WorkloadDefinitionValidator.FORMAT_VERSION);
	}

	public WorkloadProfile update(String key, ProfileInput in) {
		WorkloadProfile existing = writable(key);
		validate(in, false);
		ApplicationService.requireSameKey(key, in.key());
		return store.update(existing.id(), in, WorkloadDefinitionValidator.FORMAT_VERSION);
	}

	public void delete(String key) {
		WorkloadProfile existing = writable(key);
		try {
			store.delete(existing.id());
		} catch (DataIntegrityViolationException e) {
			throw new ConflictException("profile '" + key + "' is used by test runs; it cannot be deleted");
		}
	}

	private WorkloadProfile writable(String key) {
		WorkloadProfile p = get(key);
		if (p.builtin()) {
			throw new ConflictException("profile '" + key + "' is built in and read-only; create a copy instead");
		}
		return p;
	}

	private static void validate(ProfileInput in, boolean create) {
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		List<String> errors = new ArrayList<>();
		if (create) {
			Inputs.key("key", in.key(), errors);
		}
		Inputs.text("name", in.name(), 200, errors);
		Inputs.required("kind", in.kind(), errors);
		Inputs.required("definition", in.definition(), errors);
		ValidationException.throwIfAny(errors);
		WorkloadDefinitionValidator.validate(in.definition());
	}
}
