package com.iyensoft.loadtest.controlplane.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.converter.ConversionOptions;
import com.iyensoft.loadtest.converter.ConversionRequest;
import com.iyensoft.loadtest.converter.ConversionResult;
import com.iyensoft.loadtest.converter.Converters;
import com.iyensoft.loadtest.converter.HarToK6Converter;
import com.iyensoft.loadtest.converter.vaadin.HarScrubber;
import com.iyensoft.loadtest.converter.vaadin.VaadinHarConverter;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Turns an uploaded browser recording into a runnable scenario version: scrubs credentials and session secrets,
 * converts server-side (so the stored script always matches the stored recording), and stores the script, its
 * runtime, data templates and the scrubbed HAR as immutable artifacts. The raw upload is never persisted.
 */
@Service
@Transactional
public class RecordingService {

	private static final Logger LOG = LoggerFactory.getLogger(RecordingService.class);
	private static final Pattern ENV_NAME = Pattern.compile("^[A-Z_][A-Z0-9_]{0,63}$");
	private static final Pattern COLUMN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]{0,63}$");
	private static final String DEFAULT_PASSWORD_ENV = "LOADTEST_PASSWORD";

	private final ScenarioService scenarios;
	private final JsonMapper json;

	public RecordingService(ScenarioService scenarios, JsonMapper json) {
		this.scenarios = scenarios;
		this.json = json;
	}

	/**
	 * @param har   uploaded HAR (may contain secrets; only its scrubbed copy is kept)
	 * @param files optional data files that replace the generated templates of the same name, e.g. a real
	 *              {@code <scenario>-users.csv}
	 */
	public RecordingImport importRecording(String appKey, String scenarioKey, byte[] har, RecordingOptions in,
			List<ArtifactUpload> files) {
		RecordingOptions o = in == null ? RecordingOptions.defaults() : in;
		List<ArtifactUpload> extra = files == null ? List.of() : files;
		scenarios.get(appKey, scenarioKey);
		ConversionOptions options = options(o);
		HarToK6Converter converter = converter(o.converterId());

		HarScrubber.Report scrub;
		ByteArrayOutputStream clean = new ByteArrayOutputStream(har.length);
		try {
			scrub = new HarScrubber().scrub(new ByteArrayInputStream(har), clean);
		}
		catch (IOException | JacksonException e) {
			throw new ValidationException("har is not a valid HAR file: " + e.getMessage());
		}

		Path work = null;
		try {
			work = Files.createTempDirectory("recording-");
			Path harFile = work.resolve(ScenarioService.RECORDING_ARTIFACT);
			Files.write(harFile, clean.toByteArray());
			ConversionResult result = converter.convert(
					new ConversionRequest(harFile, work.resolve("out"), scenarioKey, options));

			Map<String, ArtifactUpload> artifacts = new LinkedHashMap<>();
			put(artifacts, result.script());
			for (Path support : result.supportFiles()) {
				put(artifacts, support);
			}
			List<String> errors = new ArrayList<>();
			for (ArtifactUpload f : extra) {
				if (f.name() != null && (f.name().endsWith(".js") || f.name().equals(ScenarioService.RECORDING_ARTIFACT))) {
					errors.add("file '" + f.name() + "' would replace generated code or the recording; "
							+ "upload data files only");
				}
				artifacts.put(f.name(), f);
			}
			ValidationException.throwIfAny(errors);
			artifacts.put(ScenarioService.RECORDING_ARTIFACT, new ArtifactUpload(ScenarioService.RECORDING_ARTIFACT,
					"application/json", clean.toByteArray()));

			String scriptName = result.script().getFileName().toString();
			String script = Files.readString(result.script());
			ObjectNode definition = definition(scriptName, script, artifacts.keySet(), o, options);
			ScenarioVersion version = scenarios.addVersion(appKey, scenarioKey,
					new ScenarioVersionInput(definition, converter.id(), converter.version(), null, null),
					List.copyOf(artifacts.values()));
			LOG.info("recording imported app={} scenario={} version={} converter={} replayed={} skipped={} "
					+ "warnings={} scrubbed(headers={}, cookies={}, values={})", appKey, scenarioKey,
					version.version(), converter.id(), result.replayedRequests(), result.skippedRequests(),
					result.warnings().size(), scrub.headersRemoved(), scrub.cookiesRemoved(), scrub.valuesRedacted());
			return new RecordingImport(version, scenarios.artifacts(appKey, scenarioKey, version.version()),
					result.replayedRequests(), result.skippedRequests(), result.warnings(), scrub.headersRemoved(),
					scrub.cookiesRemoved(), scrub.valuesRedacted());
		}
		catch (IOException e) {
			throw new UncheckedIOException("conversion failed", e);
		}
		catch (IllegalArgumentException | IllegalStateException | JacksonException e) {
			throw new ValidationException("the recording could not be converted: " + e.getMessage());
		}
		finally {
			deleteQuietly(work);
		}
	}

	private static ConversionOptions options(RecordingOptions o) {
		List<String> errors = new ArrayList<>();
		Map<String, String> parameters = o.parameters() == null ? Map.of() : o.parameters();
		parameters.forEach((literal, column) -> {
			if (literal == null || literal.isEmpty()) {
				errors.add("parameters: recorded values must not be empty");
			}
			if (column == null || !COLUMN.matcher(column).matches()) {
				errors.add("parameters: column '" + column + "' must match " + COLUMN.pattern());
			}
		});
		String passwordEnv = o.passwordEnv() == null ? DEFAULT_PASSWORD_ENV : o.passwordEnv();
		if (!ENV_NAME.matcher(passwordEnv).matches()) {
			errors.add("passwordEnv must be an environment variable name matching " + ENV_NAME.pattern());
		}
		List<String> expect = o.expectTexts() == null ? List.of() : o.expectTexts();
		if (expect.stream().anyMatch(t -> t == null || t.isBlank() || t.length() > 200)) {
			errors.add("expectTexts must be non-blank and at most 200 characters each");
		}
		ValidationException.throwIfAny(errors);
		ConversionOptions defaults = ConversionOptions.defaults();
		return new ConversionOptions(parameters, Boolean.TRUE.equals(o.includeStatic()),
				o.usernameField() == null ? defaults.usernameField() : o.usernameField(),
				o.passwordField() == null ? defaults.passwordField() : o.passwordField(), passwordEnv, expect);
	}

	private static HarToK6Converter converter(String id) {
		if (id == null || id.isBlank() || VaadinHarConverter.ID.equals(id)) {
			return new VaadinHarConverter();
		}
		try {
			return Converters.byId(id);
		}
		catch (IllegalArgumentException e) {
			throw new ValidationException("converterId: " + e.getMessage());
		}
	}

	/** Definition format 1 describing what the generated script expects from a worker. */
	private ObjectNode definition(String scriptName, String script, java.util.Set<String> files, RecordingOptions o,
			ConversionOptions options) {
		ObjectNode def = json.createObjectNode();
		def.put("formatVersion", 1).put("engine", "k6");
		def.putObject("script").put("type", "vaadin-k6").put("ref", scriptName);
		if (o.thinkTime() != null && o.thinkTime().isObject()) {
			def.set("thinkTime", o.thinkTime());
		}
		String base = scriptName.substring(0, scriptName.length() - ".js".length());
		ObjectNode data = json.createObjectNode();
		if (files.contains(base + "-users.csv")) {
			// One account per virtual user (exec.vu.idInTest is unique across all workers of a run).
			data.putObject("users").put("source", base + "-users.csv").put("partition", "per-vu");
		}
		if (files.contains(base + "-data.csv")) {
			// One row per iteration (exec.scenario.iterationInTest), so concurrent users edit different records.
			data.putObject("rows").put("source", base + "-data.csv").put("partition", "per-iteration");
		}
		if (!data.isEmpty()) {
			def.set("data", data);
		}
		if (script.contains("__ENV." + options.passwordEnv())) {
			def.putArray("secrets").addObject().put("env", options.passwordEnv()).put("credential", "test-users");
		}
		if (!options.expectedTexts().isEmpty()) {
			def.putArray("assertions").addObject().put("type", "business-outcome")
					.put("metric", "business_outcome_ok").put("min", 0.99);
		}
		return def;
	}

	private static void put(Map<String, ArtifactUpload> artifacts, Path file) throws IOException {
		String name = file.getFileName().toString();
		artifacts.put(name, new ArtifactUpload(name, null, Files.readAllBytes(file)));
	}

	private static void deleteQuietly(Path dir) {
		if (dir == null) {
			return;
		}
		try (Stream<Path> paths = Files.walk(dir)) {
			paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
		}
		catch (IOException e) {
			LOG.warn("could not delete temporary conversion directory {}", dir);
		}
	}
}
