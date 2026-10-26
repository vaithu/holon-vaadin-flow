package com.iyensoft.vaadin.flow.io.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.holonplatform.core.property.PropertyBox;

import com.iyensoft.vaadin.flow.io.TestProducts;

class ImportSchemaTest {

	private final ImportSchema schema = TestProducts.schema();

	@Test
	void exposesHeadersInColumnOrder() {
		assertThat(schema.getHeaders()).containsExactly("Id", "Code", "Name", "Quantity", "Launch date");
	}

	@Test
	void exampleRowIsItselfImportable() {
		final List<String> example = schema.getExampleRow();
		final Map<String, Integer> positions = schema.resolveHeaders(schema.getHeaders());
		final PropertyBox row = schema.toRow(example, positions, 2);
		assertThat(row.getValue(TestProducts.CODE)).isNotNull();
	}

	@Test
	void matchesHeadersIgnoringCaseAndSurroundingSpace() {
		final Map<String, Integer> positions = schema
				.resolveHeaders(List.of("  id ", "CODE", "name", "QUANTITY", "Launch Date"));
		assertThat(positions).containsEntry("Code", 1).containsEntry("Launch date", 4);
	}

	@Test
	void ignoresExtraColumnsInTheFile() {
		final Map<String, Integer> positions = schema
				.resolveHeaders(List.of("Id", "Code", "Name", "Quantity", "Launch date", "Internal notes"));
		assertThat(positions).hasSize(5);
	}

	@Test
	void toleratesOptionalColumnsBeingAbsent() {
		final Map<String, Integer> positions = schema.resolveHeaders(List.of("Code", "Name"));
		final PropertyBox row = schema.toRow(List.of("P-1", "Widget"), positions, 2);
		assertThat(row.getValue(TestProducts.NAME)).isEqualTo("Widget");
		assertThat(row.getValueIfPresent(TestProducts.QUANTITY)).isEmpty();
	}

	@Test
	void reportsAMissingRequiredColumnAgainstTheHeaderRow() {
		assertThatThrownBy(() -> schema.resolveHeaders(List.of("Id", "Name")))
				.isInstanceOf(ImportRowException.class)
				.satisfies(e -> assertThat(((ImportRowException) e).getRowNumber()).isEqualTo(1))
				.hasMessageContaining("Code");
	}

	@Test
	void parsesAWellFormedRow() {
		final Map<String, Integer> positions = schema.resolveHeaders(schema.getHeaders());
		final PropertyBox row = schema.toRow(List.of("7", "P-7", "Widget", "42", "2024-03-07"), positions, 5);
		assertThat(row.getValue(TestProducts.ID)).isEqualTo(7L);
		assertThat(row.getValue(TestProducts.QUANTITY)).isEqualTo(42);
		assertThat(row.getValue(TestProducts.LAUNCH_DATE)).isEqualTo(LocalDate.of(2024, 3, 7));
	}

	@Test
	void aBadCellIdentifiesTheRowColumnValueAndAFix() {
		final Map<String, Integer> positions = schema.resolveHeaders(schema.getHeaders());
		assertThatThrownBy(() -> schema.toRow(List.of("7", "P-7", "Widget", "many", "2024-03-07"), positions, 5))
				.isInstanceOf(ImportRowException.class).satisfies(thrown -> {
					final ImportRowException e = (ImportRowException) thrown;
					assertThat(e.getRowNumber()).isEqualTo(5);
					assertThat(e.getColumnHeader()).contains("Quantity");
					assertThat(e.getRawValue()).contains("many");
					assertThat(e.getHowToFix()).isNotBlank();
					assertThat(e.getExample()).isPresent();
					assertThat(e.getUserMessage()).contains("5").contains("Quantity");
				});
	}

	@Test
	void aMissingRequiredValueIsReportedAgainstItsOwnColumn() {
		final Map<String, Integer> positions = schema.resolveHeaders(schema.getHeaders());
		assertThatThrownBy(() -> schema.toRow(List.of("7", "   ", "Widget", "1", ""), positions, 9))
				.isInstanceOf(ImportRowException.class)
				.satisfies(e -> assertThat(((ImportRowException) e).getColumnHeader()).contains("Code"));
	}

	@Test
	void rejectsDuplicateHeadersWhenTheSchemaIsBuilt() {
		assertThatThrownBy(() -> ImportSchema.builder("Product", TestProducts.TARGET)
				.column(ImportColumn.of(TestProducts.CODE, "Code"))
				.column(ImportColumn.of(TestProducts.NAME, "code")).build())
				.isInstanceOf(IllegalArgumentException.class);
	}

}
