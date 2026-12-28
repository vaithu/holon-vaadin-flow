package com.iyensoft.loadtest.controlplane.definition;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.iyensoft.loadtest.controlplane.domain.ProfileKind;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Every template in {@code profiles/} must be a valid {@code POST /api/v1/profiles} body. */
class ProfileTemplatesTest {

	private static final Path DIR = Path.of("..", "profiles");

	@Test
	void templatesAreValidProfiles() throws IOException {
		List<Path> files;
		try (Stream<Path> s = Files.list(DIR)) {
			files = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
		}
		assertThat(files).hasSizeGreaterThanOrEqualTo(5);
		JsonMapper json = JsonMapper.builder().build();
		for (Path f : files) {
			JsonNode p = json.readTree(f.toFile());
			assertThat(p.propertyNames()).as(f.toString()).containsExactlyInAnyOrder("key", "name", "kind",
					"definition");
			assertThat(f.getFileName().toString()).isEqualTo(p.path("key").asString() + ".json");
			ProfileKind.of(p.path("kind").asString());
			WorkloadShape shape = WorkloadDefinitionValidator.validate(p.path("definition"));
			assertThat(shape.peakVus()).as(f.toString()).isGreaterThanOrEqualTo(5000);
		}
	}
}
