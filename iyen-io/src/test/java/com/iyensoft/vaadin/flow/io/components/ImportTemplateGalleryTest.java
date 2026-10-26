package com.iyensoft.vaadin.flow.io.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.holonplatform.core.datastore.DataTarget;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.dom.Element;

import com.iyensoft.vaadin.flow.io.TestProducts;
import com.iyensoft.vaadin.flow.io.catalog.ImportTemplateCatalog;
import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Covers what the end-to-end walkthrough cannot: the filter, which only appears once an
 * application has more imports than fit comfortably on one screen.
 */
class ImportTemplateGalleryTest {

	private static ImportSchema schema(String label, String extraHeader) {
		return ImportSchema.builder(label, DataTarget.named(label))
				.column(ImportColumn.of(TestProducts.CODE, "Reference").required())
				.column(ImportColumn.of(TestProducts.NAME, extraHeader)).build();
	}

	private static ImportTemplateCatalog catalog() {
		return ImportTemplateCatalog.builder().entry(schema("Product", "Name"), "Everything you sell.")
				.entry(schema("Sales order", "Customer"), "Orders placed by your customers.")
				.entry(schema("Supplier", "VAT number"), "Companies you buy from.")
				.entry(schema("Price list", "Currency"), "What you charge, per customer group.")
				.entry(schema("Stock count", "Warehouse"), "The result of a physical count.").build();
	}

	/** The card for each entry is tagged with the entry key, which is how the page identifies it. */
	private static List<String> visibleKeys(Component component) {
		return flatten(component.getElement()).map(element -> element.getAttribute("data-import-key"))
				.filter(key -> key != null).toList();
	}

	private static Stream<Element> flatten(Element element) {
		return Stream.concat(Stream.of(element), element.getChildren().flatMap(ImportTemplateGalleryTest::flatten));
	}

	@Test
	@DisplayName("Every import gets a card, in catalogue order")
	void rendersOneCardPerEntry() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(catalog());

		assertEquals(List.of("product", "sales-order", "supplier", "price-list", "stock-count"), visibleKeys(gallery));
	}

	@Test
	@DisplayName("The filter matches the name of the record")
	void filtersByEntityLabel() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(catalog());

		gallery.filter("order");

		assertEquals(List.of("sales-order"), visibleKeys(gallery));
	}

	@Test
	@DisplayName("The filter matches a column heading, so 'the file with the VAT number' is findable")
	void filtersByColumnHeading() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(catalog());

		gallery.filter("vat");

		assertEquals(List.of("supplier"), visibleKeys(gallery));
	}

	@Test
	@DisplayName("The filter matches the description")
	void filtersByDescription() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(catalog());

		gallery.filter("physical count");

		assertEquals(List.of("stock-count"), visibleKeys(gallery));
	}

	@Test
	@DisplayName("A filter that matches nothing says so instead of showing an empty page")
	void explainsAnEmptyResult() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(catalog());

		gallery.filter("nothing matches this");

		assertTrue(visibleKeys(gallery).isEmpty());
		assertTrue(flatten(gallery.getElement())
				.anyMatch(element -> "No import matches that search.".equals(element.getText())),
				"The user should be told why the page is empty");
	}

	@Test
	@DisplayName("Clearing the filter brings every import back")
	void clearingTheFilterRestoresEverything() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(catalog());

		gallery.filter("supplier");
		gallery.filter("   ");

		assertEquals(5, visibleKeys(gallery).size());
	}

	@Test
	@DisplayName("A single-import catalogue offers no archive and no filter, which would be noise")
	void hidesArchiveAndFilterForASingleEntry() {
		final ImportTemplateGallery gallery = new ImportTemplateGallery(
				ImportTemplateCatalog.builder().entry(TestProducts.schema(), "Everything you sell.").build());

		assertFalse(flatten(gallery.getElement()).anyMatch(element -> "Download all Excel templates (.zip)"
				.equals(element.getText())), "One import needs no zip of everything");
		assertFalse(flatten(gallery.getElement()).anyMatch(element -> "vaadin-text-field".equals(element.getTag())),
				"One import needs no search field");
		assertEquals(List.of("product"), visibleKeys(gallery));
	}

}
