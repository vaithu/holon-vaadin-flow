package com.iyensoft.vaadin.flow.io.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.iyensoft.vaadin.flow.io.TestProducts;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.format.TabularWriter;
import com.iyensoft.vaadin.flow.io.schema.ImportRowException;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

class BulkImporterTest {

	private final ImportSchema schema = TestProducts.schema();
	private RecordingDatastore store;

	@TempDir
	Path dir;

	@BeforeEach
	void setUp() {
		store = new RecordingDatastore();
	}

	@Test
	void importsEveryRowOfAValidFile() throws Exception {
		final Path file = csv(row(1, "P-1", "Widget"), row(2, "P-2", "Gadget"), row(3, "P-3", "Doohickey"));

		final BulkImportResult result = importer(10).importFrom(file, TabularFormat.csv(),
				BulkProgressListener.noop());

		assertThat(result.succeeded()).isTrue();
		assertThat(result.getRowsRead()).isEqualTo(3);
		assertThat(result.getRowsWritten()).isEqualTo(3);
		assertThat(store.committedRows()).hasSize(3);
		assertThat(store.rollbacks()).isZero();
	}

	@Test
	void writesInBatchesOfTheConfiguredSize() throws Exception {
		final Path file = csv(row(1, "P-1", "A"), row(2, "P-2", "B"), row(3, "P-3", "C"), row(4, "P-4", "D"),
				row(5, "P-5", "E"));

		final BulkImportResult result = importer(2).importFrom(file, TabularFormat.csv(), BulkProgressListener.noop());

		assertThat(result.succeeded()).isTrue();
		assertThat(result.getBatches()).isEqualTo(3);
		assertThat(store.batchSizes()).containsExactly(2, 2, 1);
	}

	@Test
	void reportsProgressThatEndsInDone() throws Exception {
		final Path file = csv(row(1, "P-1", "A"), row(2, "P-2", "B"), row(3, "P-3", "C"));
		final List<BulkProgress> seen = new ArrayList<>();

		importer(2).importFrom(file, TabularFormat.csv(), seen::add);

		assertThat(seen).isNotEmpty();
		assertThat(seen.getFirst().phase()).isEqualTo(BulkProgress.Phase.PREPARING);
		assertThat(seen.getLast().phase()).isEqualTo(BulkProgress.Phase.DONE);
		assertThat(seen).anyMatch(p -> p.phase() == BulkProgress.Phase.WRITING);
		assertThat(seen).anyMatch(p -> p.phase() == BulkProgress.Phase.COMMITTING);
	}

	@Test
	void aSingleUnparseableCellRollsBackEverythingAndNamesTheRow() throws Exception {
		// row 4 of the file (header is row 1) carries a quantity that is not a number
		final Path file = csv(row(1, "P-1", "A"), row(2, "P-2", "B"), "3,P-3,C,many,2024-01-01");

		final BulkImportResult result = importer(10).importFrom(file, TabularFormat.csv(),
				BulkProgressListener.noop());

		assertThat(result.succeeded()).isFalse();
		assertThat(store.committedRows()).isEmpty();
		assertThat(store.rollbacks()).isGreaterThanOrEqualTo(1);

		final ImportRowException failure = failure(result);
		assertThat(failure.getRowNumber()).isEqualTo(4);
		assertThat(failure.getColumnHeader()).contains("Quantity");
		assertThat(failure.getRawValue()).contains("many");
		assertThat(failure.getHowToFix()).isNotBlank();
		assertThat(failure.getExample()).isPresent();
	}

	@Test
	void nothingIsKeptEvenWhenEarlierBatchesAlreadySucceeded() throws Exception {
		// the first batch is written before the bad row in the second batch is reached
		final Path file = csv(row(1, "P-1", "A"), row(2, "P-2", "B"), "3,P-3,C,oops,2024-01-01");

		final BulkImportResult result = importer(2).importFrom(file, TabularFormat.csv(), BulkProgressListener.noop());

		assertThat(result.succeeded()).isFalse();
		assertThat(store.batchSizes()).isNotEmpty();
		assertThat(store.committedRows()).isEmpty();
	}

	@Test
	void aDatastoreRejectionIsPinpointedToTheOffendingRow() throws Exception {
		final Path file = csv(row(1, "P-1", "A"), row(2, "P-2", "B"), row(3, "P-3", "C"), row(4, "P-4", "D"));
		store.rejectRowsWhere(box -> "P-3".equals(box.getValue(TestProducts.CODE)));

		final BulkImportResult result = importer(4).importFrom(file, TabularFormat.csv(), BulkProgressListener.noop());

		assertThat(result.succeeded()).isFalse();
		assertThat(store.committedRows()).isEmpty();
		// the diagnostic pass runs in its own transaction, so more than one is started
		assertThat(store.transactionsStarted()).isGreaterThan(1);
		// P-3 is the fourth line of the file: header, P-1, P-2, P-3
		assertThat(failure(result).getRowNumber()).isEqualTo(4);
	}

	@Test
	void aMissingRequiredColumnFailsBeforeAnythingIsWritten() throws Exception {
		final Path file = dir.resolve("no-code.csv");
		Files.writeString(file, "Id,Name\n1,Widget\n");

		final BulkImportResult result = importer(10).importFrom(file, TabularFormat.csv(),
				BulkProgressListener.noop());

		assertThat(result.succeeded()).isFalse();
		assertThat(failure(result).getRowNumber()).isEqualTo(1);
		assertThat(failure(result).getUserMessage()).contains("Code");
		assertThat(store.batchSizes()).isEmpty();
		assertThat(store.committedRows()).isEmpty();
	}

	@Test
	void anEmptyFileIsRejectedWithAnActionableMessage() throws Exception {
		final Path file = dir.resolve("empty.csv");
		Files.writeString(file, String.join(",", schema.getHeaders()) + "\n");

		final BulkImportResult result = importer(10).importFrom(file, TabularFormat.csv(),
				BulkProgressListener.noop());

		assertThat(result.succeeded()).isFalse();
		assertThat(failure(result).getHowToFix()).isNotBlank();
		assertThat(store.committedRows()).isEmpty();
	}

	@Test
	void aRowValidatorCanRejectACombinationOfValues() throws Exception {
		final Path file = csv(row(1, "P-1", "A"), "2,P-2,B,-5,2024-01-01");

		final BulkImportResult result = BulkImporter.builder(store.datastore(), schema).batchSize(10)
				.rowValidator(box -> {
					final Integer quantity = box.getValueIfPresent(TestProducts.QUANTITY).orElse(0);
					if (quantity < 0) {
						throw new com.iyensoft.vaadin.flow.io.schema.ValueParseException(
								"quantity cannot be negative");
					}
				}).build().importFrom(file, TabularFormat.csv(), BulkProgressListener.noop());

		assertThat(result.succeeded()).isFalse();
		assertThat(failure(result).getRowNumber()).isEqualTo(3);
		assertThat(store.committedRows()).isEmpty();
	}

	// =========================================================================

	private BulkImporter importer(int batchSize) {
		return BulkImporter.builder(store.datastore(), schema).batchSize(batchSize).build();
	}

	private static ImportRowException failure(BulkImportResult result) {
		return result.getFailure().orElseThrow(() -> new AssertionError("Expected the import to report a failure"));
	}

	private static String row(int id, String code, String name) {
		return id + "," + code + "," + name + "," + (id * 10) + ",2024-01-0" + Math.min(id, 9);
	}

	private Path csv(String... rows) throws Exception {
		final Path file = dir.resolve("import-" + rows.length + "-" + System.nanoTime() + ".csv");
		try (var out = Files.newOutputStream(file); TabularWriter writer = TabularFormat.csv().createWriter(out)) {
			writer.writeHeader(schema.getHeaders());
			for (String row : rows) {
				writer.writeRow(List.of(row.split(",", -1)));
			}
			writer.finish();
		}
		return file;
	}

}
