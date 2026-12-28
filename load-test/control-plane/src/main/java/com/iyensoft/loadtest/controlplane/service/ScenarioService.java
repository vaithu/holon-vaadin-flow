package com.iyensoft.loadtest.controlplane.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.definition.ScenarioDefinitionValidator;
import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.Scenario;
import com.iyensoft.loadtest.controlplane.domain.ScenarioArtifact;
import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.store.ArtifactStore;
import com.iyensoft.loadtest.controlplane.store.ScenarioStore;

/** Scenario management: metadata plus immutable, versioned definitions. */
@Service
@Transactional
public class ScenarioService {

	/** Name under which the scrubbed recording of a converted version is stored. */
	public static final String RECORDING_ARTIFACT = "recording.har";
	static final int MAX_ARTIFACTS = 32;
	private static final Pattern ARTIFACT_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$");

	private final ApplicationService applications;
	private final ScenarioStore store;
	private final ArtifactStore artifacts;

	public ScenarioService(ApplicationService applications, ScenarioStore store, ArtifactStore artifacts) {
		this.applications = applications;
		this.store = store;
		this.artifacts = artifacts;
	}

	@Transactional(readOnly = true)
	public List<Scenario> list(String appKey) {
		return store.findByApplication(applications.get(appKey).id());
	}

	@Transactional(readOnly = true)
	public Scenario get(String appKey, String key) {
		return store.findByKey(applications.get(appKey).id(), key).orElseThrow(
				() -> new NotFoundException("scenario '" + key + "' not found in application '" + appKey + "'"));
	}

	public Scenario create(String appKey, ScenarioInput in) {
		Application app = applications.get(appKey);
		validate(in, true);
		if (store.findByKey(app.id(), in.key()).isPresent()) {
			throw new ConflictException("scenario '" + in.key() + "' already exists");
		}
		return store.insert(app.id(), in);
	}

	public Scenario update(String appKey, String key, ScenarioInput in) {
		Scenario scenario = get(appKey, key);
		validate(in, false);
		ApplicationService.requireSameKey(key, in.key());
		boolean modifies = in.modifiesData() == null || in.modifiesData();
		if (modifies != scenario.modifiesData()) {
			// Stored versions must stay valid under the new flag (e.g. no shared data partition for writes).
			for (ScenarioVersion v : store.findVersions(scenario.id())) {
				ScenarioDefinitionValidator.validate(v.definition(), modifies);
			}
		}
		return store.update(scenario.id(), in);
	}

	public void delete(String appKey, String key) {
		Scenario scenario = get(appKey, key);
		if (store.usedByRuns(scenario.id())) {
			throw new ConflictException("scenario '" + key + "' is used by test runs; it cannot be deleted");
		}
		store.delete(scenario.id());
	}

	@Transactional(readOnly = true)
	public List<ScenarioVersion> versions(String appKey, String key) {
		return store.findVersions(get(appKey, key).id());
	}

	@Transactional(readOnly = true)
	public ScenarioVersion version(String appKey, String key, int version) {
		Scenario scenario = get(appKey, key);
		return store.findVersion(scenario.id(), version).orElseThrow(
				() -> new NotFoundException("version " + version + " of scenario '" + key + "' not found"));
	}

	public ScenarioVersion addVersion(String appKey, String key, ScenarioVersionInput in) {
		return addVersion(appKey, key, in, List.of());
	}

	/**
	 * Stores a new version together with the files a worker needs to run it. With files, the definition's
	 * {@code script.ref} must name one of them and the script checksum is derived from its content.
	 */
	public ScenarioVersion addVersion(String appKey, String key, ScenarioVersionInput in,
			List<ArtifactUpload> files) {
		Scenario scenario = get(appKey, key);
		if (in == null || in.definition() == null) {
			throw new ValidationException("definition is required");
		}
		List<String> errors = new ArrayList<>();
		Inputs.optText("converterId", in.converterId(), 64, errors);
		Inputs.optText("converterVersion", in.converterVersion(), 32, errors);
		Inputs.sha256("harSha256", in.harSha256(), errors);
		Inputs.sha256("scriptSha256", in.scriptSha256(), errors);
		String scriptSha = in.scriptSha256();
		String harSha = in.harSha256();
		if (!files.isEmpty()) {
			checkFiles(files, errors);
			String ref = in.definition().path("script").path("ref").asString(null);
			ArtifactUpload script = files.stream().filter(f -> f.name().equals(ref)).findFirst().orElse(null);
			if (ref != null && script == null) {
				errors.add("script.ref '" + ref + "' is not among the uploaded files");
			}
			else if (script != null) {
				if (scriptSha != null && !scriptSha.equals(script.sha256())) {
					errors.add("scriptSha256 does not match the uploaded script");
				}
				scriptSha = script.sha256();
			}
			ArtifactUpload har = files.stream().filter(f -> f.name().equals(RECORDING_ARTIFACT)).findFirst()
					.orElse(null);
			if (har != null && harSha == null) {
				harSha = har.sha256();
			}
		}
		ValidationException.throwIfAny(errors);
		ScenarioDefinitionValidator.validate(in.definition(), scenario.modifiesData());
		ScenarioVersion version = store.insertVersion(scenario.id(), in.definition().path("formatVersion").asInt(1),
				new ScenarioVersionInput(in.definition(), in.converterId(), in.converterVersion(), harSha, scriptSha),
				Inputs.currentUser());
		for (ArtifactUpload f : files) {
			artifacts.insert(version.id(), f);
		}
		return version;
	}

	@Transactional(readOnly = true)
	public List<ScenarioArtifact> artifacts(String appKey, String key, int version) {
		return artifacts.findByVersion(version(appKey, key, version).id());
	}

	/** Listing by version id, which is what a run's configuration snapshot hands to workers. */
	@Transactional(readOnly = true)
	public List<ScenarioArtifact> artifacts(UUID versionId) {
		return artifacts.findByVersion(versionId);
	}

	/** Download by version id, which is what a run's configuration snapshot hands to workers. */
	@Transactional(readOnly = true)
	public ArtifactStore.Content artifact(UUID versionId, String name) {
		return artifacts.findContent(versionId, name).orElseThrow(
				() -> new NotFoundException("artifact '" + name + "' of scenario version " + versionId + " not found"));
	}

	private static void checkFiles(List<ArtifactUpload> files, List<String> errors) {
		if (files.size() > MAX_ARTIFACTS) {
			errors.add("at most " + MAX_ARTIFACTS + " files per version");
		}
		Set<String> names = new HashSet<>();
		for (ArtifactUpload f : files) {
			if (f.name() == null || !ARTIFACT_NAME.matcher(f.name()).matches()) {
				errors.add("file name '" + f.name() + "' must match " + ARTIFACT_NAME.pattern()
						+ " (no directories)");
			}
			else if (!names.add(f.name())) {
				errors.add("file '" + f.name() + "' is listed twice");
			}
		}
	}

	private static void validate(ScenarioInput in, boolean create) {
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		List<String> errors = new ArrayList<>();
		if (create) {
			Inputs.key("key", in.key(), errors);
		}
		Inputs.text("name", in.name(), 200, errors);
		ValidationException.throwIfAny(errors);
	}
}
