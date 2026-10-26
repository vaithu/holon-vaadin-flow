package com.iyensoft.vaadin.flow.io.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.holonplatform.core.property.PropertyBox;

import com.iyensoft.vaadin.flow.io.TestProducts;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.format.TabularReader;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

class BulkExporterTest {

	private final ImportSchema schema = TestProducts.schema();

	static List<TabularFormat> formats() {
		return TabularFormat.supported();
	}

	@ParameterizedTest
	@MethodSource("formats")
	void exportedRowsCanBeImportedBackUnchanged(TabularFormat format) throws Exception {
		final List<PropertyBox> source = List.of(
				TestProducts.product(1, "P-1", "Widget", 1200, LocalDate.of(2024, 1, 31)),
				TestProducts.product(2, "P-2", "Gadget, large", 7, LocalDate.of(2025, 12, 1)));

		final byte[] bytes = export(format, source, BulkProgressListener.noop());

		final List<PropertyBox> readBack = new ArrayList<>();
		try (TabularReader reader = format.createReader(new ByteArrayInputStream(bytes))) {
			final Map<String, Integer> positions = schema.resolveHeaders(reader.getHeaders());
			while (reader.next()) {
				readBack.add(schema.toRow(reader.getRow(), positions, reader.getRowNumber()));
			}
		}

		assertThat(readBack).hasSize(2);
		assertThat(readBack.get(0).getValue(TestProducts.CODE)).isEqualTo("P-1");
		assertThat(readBack.get(0).getValue(TestProducts.QUANTITY)).isEqualTo(1200);
		assertThat(readBack.get(1).getValue(TestProducts.NAME)).isEqualTo("Gadget, large");
		assertThat(readBack.get(1).getValue(TestProducts.LAUNCH_DATE)).isEqualTo(LocalDate.of(2025, 12, 1));
	}

	@ParameterizedTest
	@MethodSource("formats")
	void fetchesInBatchesAndReportsProgressEndingInDone(TabularFormat format) throws Exception {
		final List<PropertyBox> source = new ArrayList<>();
		for (int i = 1; i <= 25; i++) {
			source.add(TestProducts.product(i, "P-" + i, "Item " + i, i, LocalDate.of(2024, 1, 1)));
		}
		final List<BulkProgress> seen = new ArrayList<>();

		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		BulkExporter.builder(schema, RowSource.of(source)).batchSize(10).build().exportTo(out, format, seen::add);
		final byte[] bytes = out.toByteArray();

		assertThat(countDataRows(format, bytes)).isEqualTo(25);
		assertThat(seen.getFirst().phase()).isEqualTo(BulkProgress.Phase.PREPARING);
		assertThat(seen.getLast().phase()).isEqualTo(BulkProgress.Phase.DONE);
		// 25 rows fetched 10 at a time must be reported as three separate write steps
		assertThat(seen.stream().filter(p -> p.phase() == BulkProgress.Phase.WRITING).count())
				.isGreaterThanOrEqualTo(3);
	}

	@ParameterizedTest
	@MethodSource("formats")
	void anEmptyResultStillProducesAUsableFileWithHeaders(TabularFormat format) throws Exception {
		final byte[] bytes = export(format, List.of(), BulkProgressListener.noop());

		try (TabularReader reader = format.createReader(new ByteArrayInputStream(bytes))) {
			assertThat(schema.resolveHeaders(reader.getHeaders())).hasSize(schema.getHeaders().size());
			assertThat(reader.next()).isFalse();
		}
	}

	@ParameterizedTest
	@MethodSource("formats")
	void theFileNameCarriesTheEntityAndTheFormatExtension(TabularFormat format) {
		assertThat(BulkExporter.fileName(schema, format)).contains("roduct").endsWith("." + format.getFileExtension());
	}

	private byte[] export(TabularFormat format, List<PropertyBox> rows, BulkProgressListener listener)
			throws Exception {
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		BulkExporter.builder(schema, RowSource.of(rows)).build().exportTo(out, format, listener);
		return out.toByteArray();
	}

	private static int countDataRows(TabularFormat format, byte[] bytes) throws Exception {
		int count = 0;
		try (TabularReader reader = format.createReader(new ByteArrayInputStream(bytes))) {
			while (reader.next()) {
				count++;
			}
		}
		return count;
	}

}
