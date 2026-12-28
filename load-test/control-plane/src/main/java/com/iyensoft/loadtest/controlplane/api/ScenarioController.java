package com.iyensoft.loadtest.controlplane.api;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.iyensoft.loadtest.controlplane.domain.Scenario;
import com.iyensoft.loadtest.controlplane.domain.ScenarioArtifact;
import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;
import com.iyensoft.loadtest.controlplane.domain.WorkloadProfile;
import com.iyensoft.loadtest.controlplane.service.ArtifactUpload;
import com.iyensoft.loadtest.controlplane.service.ProfileInput;
import com.iyensoft.loadtest.controlplane.service.ProfileService;
import com.iyensoft.loadtest.controlplane.service.RecordingImport;
import com.iyensoft.loadtest.controlplane.service.RecordingOptions;
import com.iyensoft.loadtest.controlplane.service.RecordingService;
import com.iyensoft.loadtest.controlplane.service.ScenarioInput;
import com.iyensoft.loadtest.controlplane.service.ScenarioService;
import com.iyensoft.loadtest.controlplane.service.ScenarioVersionInput;
import com.iyensoft.loadtest.controlplane.store.ArtifactStore;

/** Scenarios (per application, versioned) and workload profiles (global). */
@RestController
class ScenarioController {

	private static final String BASE = "/api/v1/applications/{appKey}/scenarios";

	private final ScenarioService scenarios;
	private final ProfileService profiles;
	private final RecordingService recordings;

	ScenarioController(ScenarioService scenarios, ProfileService profiles, RecordingService recordings) {
		this.scenarios = scenarios;
		this.profiles = profiles;
		this.recordings = recordings;
	}

	@GetMapping(BASE)
	List<Scenario> list(@PathVariable("appKey") String appKey) {
		return scenarios.list(appKey);
	}

	@PostMapping(BASE)
	ResponseEntity<Scenario> create(@PathVariable("appKey") String appKey, @RequestBody ScenarioInput in) {
		Scenario s = scenarios.create(appKey, in);
		return ResponseEntity.created(URI.create("/api/v1/applications/" + appKey + "/scenarios/" + s.key())).body(s);
	}

	@GetMapping(BASE + "/{key}")
	Scenario get(@PathVariable("appKey") String appKey, @PathVariable("key") String key) {
		return scenarios.get(appKey, key);
	}

	@PutMapping(BASE + "/{key}")
	Scenario update(@PathVariable("appKey") String appKey, @PathVariable("key") String key,
			@RequestBody ScenarioInput in) {
		return scenarios.update(appKey, key, in);
	}

	@DeleteMapping(BASE + "/{key}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable("appKey") String appKey, @PathVariable("key") String key) {
		scenarios.delete(appKey, key);
	}

	@GetMapping(BASE + "/{key}/versions")
	List<ScenarioVersion> versions(@PathVariable("appKey") String appKey, @PathVariable("key") String key) {
		return scenarios.versions(appKey, key);
	}

	@PostMapping(path = BASE + "/{key}/versions", consumes = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<ScenarioVersion> addVersion(@PathVariable("appKey") String appKey,
			@PathVariable("key") String key, @RequestBody ScenarioVersionInput in) {
		ScenarioVersion v = scenarios.addVersion(appKey, key, in);
		return ResponseEntity.created(URI.create(
				"/api/v1/applications/" + appKey + "/scenarios/" + key + "/versions/" + v.version())).body(v);
	}

	@GetMapping(BASE + "/{key}/versions/{version}")
	ScenarioVersion version(@PathVariable("appKey") String appKey, @PathVariable("key") String key,
			@PathVariable("version") int version) {
		return scenarios.version(appKey, key, version);
	}

	/** A hand-written script with its files: part {@code version} (JSON) plus one {@code files} part per file. */
	@PostMapping(path = BASE + "/{key}/versions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ResponseEntity<ScenarioVersion> addVersionWithFiles(@PathVariable("appKey") String appKey,
			@PathVariable("key") String key, @RequestPart("version") ScenarioVersionInput in,
			@RequestPart(name = "files", required = false) List<MultipartFile> files) throws IOException {
		ScenarioVersion v = scenarios.addVersion(appKey, key, in, uploads(files));
		return ResponseEntity.created(URI.create(
				"/api/v1/applications/" + appKey + "/scenarios/" + key + "/versions/" + v.version())).body(v);
	}

	/**
	 * Uploads a browser recording: part {@code har}, optional part {@code options} (JSON) and optional
	 * {@code files} parts with real data sets. The HAR is scrubbed and converted on the server.
	 */
	@PostMapping(path = BASE + "/{key}/recordings", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	ResponseEntity<RecordingImport> importRecording(@PathVariable("appKey") String appKey,
			@PathVariable("key") String key, @RequestPart("har") MultipartFile har,
			@RequestPart(name = "options", required = false) RecordingOptions options,
			@RequestPart(name = "files", required = false) List<MultipartFile> files) throws IOException {
		RecordingImport result = recordings.importRecording(appKey, key, har.getBytes(), options, uploads(files));
		return ResponseEntity.created(URI.create("/api/v1/applications/" + appKey + "/scenarios/" + key
				+ "/versions/" + result.version().version())).body(result);
	}

	@GetMapping(BASE + "/{key}/versions/{version}/artifacts")
	List<ScenarioArtifact> artifacts(@PathVariable("appKey") String appKey, @PathVariable("key") String key,
			@PathVariable("version") int version) {
		return scenarios.artifacts(appKey, key, version);
	}

	/** Worker listing; the version id comes from the run configuration snapshot. */
	@GetMapping("/api/v1/scenario-versions/{versionId}/artifacts")
	List<ScenarioArtifact> artifacts(@PathVariable("versionId") UUID versionId) {
		return scenarios.artifacts(versionId);
	}

	/** Worker download; the version id comes from the run configuration snapshot. */
	@GetMapping("/api/v1/scenario-versions/{versionId}/artifacts/{name}")
	ResponseEntity<byte[]> artifact(@PathVariable("versionId") UUID versionId, @PathVariable("name") String name) {
		ArtifactStore.Content c = scenarios.artifact(versionId, name);
		return ResponseEntity.ok().contentType(MediaType.parseMediaType(c.artifact().mediaType()))
				.eTag("\"" + c.artifact().sha256() + "\"")
				.header("X-Content-SHA256", c.artifact().sha256())
				.body(c.bytes());
	}

	private static List<ArtifactUpload> uploads(List<MultipartFile> files) throws IOException {
		if (files == null) {
			return List.of();
		}
		List<ArtifactUpload> result = new ArrayList<>();
		for (MultipartFile f : files) {
			result.add(new ArtifactUpload(f.getOriginalFilename(), f.getContentType(), f.getBytes()));
		}
		return result;
	}

	// ------------------------------------------------------------------ profiles

	@GetMapping("/api/v1/profiles")
	List<WorkloadProfile> profiles() {
		return profiles.list();
	}

	@PostMapping("/api/v1/profiles")
	ResponseEntity<WorkloadProfile> createProfile(@RequestBody ProfileInput in) {
		WorkloadProfile p = profiles.create(in);
		return ResponseEntity.created(URI.create("/api/v1/profiles/" + p.key())).body(p);
	}

	@GetMapping("/api/v1/profiles/{key}")
	WorkloadProfile profile(@PathVariable("key") String key) {
		return profiles.get(key);
	}

	@PutMapping("/api/v1/profiles/{key}")
	WorkloadProfile updateProfile(@PathVariable("key") String key, @RequestBody ProfileInput in) {
		return profiles.update(key, in);
	}

	@DeleteMapping("/api/v1/profiles/{key}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteProfile(@PathVariable("key") String key) {
		profiles.delete(key);
	}
}
