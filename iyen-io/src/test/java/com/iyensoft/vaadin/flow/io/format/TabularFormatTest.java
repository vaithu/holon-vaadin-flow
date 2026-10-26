package com.iyensoft.vaadin.flow.io.format;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.iyensoft.vaadin.flow.io.TestProducts;
import com.iyensoft.vaadin.flow.io.engine.ImportTemplate;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

class TabularFormatTest {

	static List<TabularFormat> formats() {
		return TabularFormat.supported();
	}

	@ParameterizedTest
	@MethodSource("formats")
	void writesAndReadsBackTheSameRows(TabularFormat format, @TempDir Path dir) throws Exception {
		final Path file = dir.resolve("data." + format.getFileExtension());
		try (var out = Files.newOutputStream(file); TabularWriter writer = format.createWriter(out)) {
			writer.writeHeader(List.of("Code", "Name"));
			writer.writeRow(List.of("P-1", "Widget"));
			writer.writeRow(List.of("P-2", "Gadget, large"));
			writer.finish();
		}

		assertThat(readAll(format, file)).containsExactly(List.of("P-1", "Widget"), List.of("P-2", "Gadget, large"));
	}

	@ParameterizedTest
	@MethodSource("formats")
	void guidanceDoesNotLeakIntoTheDataRows(TabularFormat format, @TempDir Path dir) throws Exception {
		final Path file = dir.resolve("guided." + format.getFileExtension());
		try (var out = Files.newOutputStream(file); TabularWriter writer = format.createWriter(out)) {
			writer.writeGuidance("How to fill this in", List.of(List.of("Column", "Required"),
					List.of("Code", "Yes")));
			writer.writeHeader(List.of("Code", "Name"));
			writer.writeRow(List.of("P-1", "Widget"));
			writer.finish();
		}

		assertThat(readAll(format, file)).containsExactly(List.of("P-1", "Widget"));
	}

	@ParameterizedTest
	@MethodSource("formats")
	void aGeneratedTemplateCanBeReadBackWithTheSchemaThatProducedIt(TabularFormat format, @TempDir Path dir)
			throws Exception {
		final ImportSchema schema = TestProducts.schema();
		final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		ImportTemplate.write(schema, format, buffer);

		final Path file = dir.resolve(ImportTemplate.fileName(schema, format));
		Files.write(file, buffer.toByteArray());

		try (TabularReader reader = format.createReader(Files.newInputStream(file))) {
			assertThat(schema.resolveHeaders(reader.getHeaders())).hasSize(schema.getHeaders().size());
			assertThat(reader.next()).isTrue();
			// the example row shipped in the template must itself be importable
			assertThat(schema.toRow(reader.getRow(), schema.resolveHeaders(reader.getHeaders()),
					reader.getRowNumber())).isNotNull();
		}
	}

	@ParameterizedTest
	@MethodSource("formats")
	void reportsTheRowNumberTheUserSeesInTheirEditor(TabularFormat format, @TempDir Path dir) throws Exception {
		final Path file = dir.resolve("numbered." + format.getFileExtension());
		try (var out = Files.newOutputStream(file); TabularWriter writer = format.createWriter(out)) {
			writer.writeHeader(List.of("Code"));
			writer.writeRow(List.of("P-1"));
			writer.writeRow(List.of("P-2"));
			writer.finish();
		}

		try (TabularReader reader = format.createReader(Files.newInputStream(file))) {
			reader.next();
			assertThat(reader.getRowNumber()).isEqualTo(2);
			reader.next();
			assertThat(reader.getRowNumber()).isEqualTo(3);
		}
	}

	@ParameterizedTest
	@MethodSource("formats")
	void countsDataRowsWithoutCountingTheHeader(TabularFormat format, @TempDir Path dir) throws Exception {
		final Path file = dir.resolve("counted." + format.getFileExtension());
		try (var out = Files.newOutputStream(file); TabularWriter writer = format.createWriter(out)) {
			writer.writeHeader(List.of("Code"));
			writer.writeRow(List.of("P-1"));
			writer.writeRow(List.of("P-2"));
			writer.writeRow(List.of("P-3"));
			writer.finish();
		}

		final long count = format.countDataRows(file);
		// a format that cannot count cheaply reports -1 rather than reading the whole file twice
		if (count >= 0) {
			assertThat(count).isEqualTo(3);
		}
	}

	@org.junit.jupiter.api.Test
	void csvTolerateTheByteOrderMarkExcelWrites() throws Exception {
		final byte[] withBom = ("\uFEFFCode,Name\nP-1,Widget\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
		try (TabularReader reader = TabularFormat.csv().createReader(new ByteArrayInputStream(withBom))) {
			assertThat(reader.getHeaders()).containsExactly("Code", "Name");
		}
	}

	@ParameterizedTest
	@MethodSource("formats")
	void everyFormatDescribesItselfToTheUser(TabularFormat format) {
		assertThat(format.getDisplayName()).contains(format.getFileExtension());
		// the picker in the export dialog relies on this to explain which format to choose
		assertThat(format.getDescription()).isNotBlank();
	}

	@org.junit.jupiter.api.Test
	void resolvesFormatsByFileName() {
		assertThat(TabularFormat.forFileName("products.csv")).contains(TabularFormat.csv());
		assertThat(TabularFormat.forFileName("PRODUCTS.XLSX")).contains(TabularFormat.xlsx());
		assertThat(TabularFormat.forFileName("products.pdf")).isEmpty();
	}

	private static List<List<String>> readAll(TabularFormat format, Path file) throws Exception {
		final List<List<String>> rows = new ArrayList<>();
		try (TabularReader reader = format.createReader(Files.newInputStream(file))) {
			while (reader.next()) {
				rows.add(reader.getRow());
			}
		}
		return rows;
	}

}
