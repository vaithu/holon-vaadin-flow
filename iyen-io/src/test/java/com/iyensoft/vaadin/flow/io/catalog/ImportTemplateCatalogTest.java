package com.iyensoft.vaadin.flow.io.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.holonplatform.core.datastore.DataTarget;

import com.iyensoft.vaadin.flow.io.TestProducts;
import com.iyensoft.vaadin.flow.io.catalog.ImportTemplateCatalog.Entry;
import com.iyensoft.vaadin.flow.io.engine.ImportTemplate;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

class ImportTemplateCatalogTest {

	private static ImportSchema orders() {
		return ImportSchema.builder("Sales order", DataTarget.named("orders"))
				.column(ImportColumn.of(TestProducts.CODE, "Order number").required())
				.column(ImportColumn.of(TestProducts.NAME, "Customer")).build();
	}

	@Test
	@DisplayName("Entries keep the order they were declared in")
	void keepsDeclarationOrder() {
		final ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
				.entry(TestProducts.schema(), "Things you sell.").entry(orders(), "Orders you received.").build();

		assertEquals(2, catalog.size());
		assertEquals(List.of("Product", "Sales order"),
				catalog.getEntries().stream().map(entry -> entry.getSchema().getEntityLabel()).toList());
	}

	@Test
	@DisplayName("Keys are derived from the entity label and are URL friendly")
	void derivesKeys() {
		final ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
				.entry(TestProducts.schema(), "Things you sell.").entry(orders(), "Orders you received.").build();

		assertEquals(List.of("product", "sales-order"), catalog.getEntries().stream().map(Entry::getKey).toList());
		assertTrue(catalog.find("sales-order").isPresent());
		assertFalse(catalog.find("unknown").isPresent());
	}

	@Test
	@DisplayName("Two imports of the same entity are rejected, so no key is ambiguous")
	void rejectsDuplicateKeys() {
		final ImportTemplateCatalog.Builder builder = ImportTemplateCatalog.builder()
				.entry(TestProducts.schema(), "One.").entry(TestProducts.schema(), "Two.");

		assertThrows(IllegalStateException.class, builder::build);
	}

	@Test
	@DisplayName("The required column count matches the schema")
	void countsRequiredColumns() {
		final Entry entry = ImportTemplateCatalog.builder().entry(TestProducts.schema(), "Things you sell.").build()
				.getEntries().get(0);

		// Code and Name are required in the fixture; Id, Quantity and Launch date are not
		assertEquals(2, entry.getRequiredColumnCount());
	}

	@Test
	@DisplayName("Usage location is optional")
	void usedOnIsOptional() {
		final ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
				.entry(TestProducts.schema(), "Things you sell.")
				.entry(orders(), "Orders you received.", "Orders view").build();

		assertTrue(catalog.getEntries().get(0).getUsedOn().isEmpty());
		assertEquals("Orders view", catalog.getEntries().get(1).getUsedOn().orElseThrow());
	}

	@Test
	@DisplayName("The archive holds one named template per schema")
	void writesOneTemplatePerSchema() throws Exception {
		final ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
				.entry(TestProducts.schema(), "Things you sell.").entry(orders(), "Orders you received.").build();

		for (TabularFormat format : List.of(TabularFormat.csv(), TabularFormat.xlsx())) {
			final ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImportTemplate.writeArchive(catalog.getSchemas(), format, out);

			final List<String> names = new ArrayList<>();
			try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
				ZipEntry entry;
				while ((entry = zip.getNextEntry()) != null) {
					names.add(entry.getName());
					// an entry that closed the archive early would read back as empty
					assertTrue(zip.readAllBytes().length > 0, "Template " + entry.getName() + " is empty");
				}
			}

			assertEquals(catalog.getSchemas().stream().map(schema -> ImportTemplate.fileName(schema, format)).toList(),
					names);
		}
	}

	@Test
	@DisplayName("The archive file name names the format it contains")
	void namesTheArchive() {
		assertEquals("import-templates-csv.zip", ImportTemplate.archiveFileName(TabularFormat.csv()));
		assertEquals("import-templates-xlsx.zip", ImportTemplate.archiveFileName(TabularFormat.xlsx()));
	}

}
