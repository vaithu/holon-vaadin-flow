package com.iyensoft.vaadin.flow.io.components;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.theme.lumo.LumoUtility;

import com.iyensoft.vaadin.flow.io.catalog.ImportTemplateCatalog;
import com.iyensoft.vaadin.flow.io.catalog.ImportTemplateCatalog.Entry;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * A self-service page body listing every import the application offers, each with its own
 * downloadable template and an on-screen description of the file it accepts.
 *
 * <p>
 * The point of gathering them in one place is that a user looking for "the spreadsheet I have to
 * fill in" does not have to know which screen the import lives on, nor guess which of several
 * formats applies to which record type. Everything shown here is generated from the same
 * {@link ImportSchema} instances the importers validate against, so the page cannot describe a
 * format that would then be rejected.
 * </p>
 *
 * <pre>{@code
 * add(new ImportTemplateGallery(catalog));
 * }</pre>
 *
 * @since 12.0.1
 */
public class ImportTemplateGallery extends Composite<Div> {

	private static final long serialVersionUID = 1L;

	/** Above this many entries, hunting through the list stops being pleasant without a filter. */
	private static final int FILTER_THRESHOLD = 4;

	private final transient ImportTemplateCatalog catalog;
	private final Div cards = new Div();
	private final Span emptyMessage = new Span("No import matches that search.");

	/**
	 * Create a gallery for a catalogue.
	 *
	 * @param catalog the imports to list; must not be {@code null}
	 */
	public ImportTemplateGallery(ImportTemplateCatalog catalog) {
		this.catalog = Objects.requireNonNull(catalog, "Catalog must not be null");

		final Div root = getContent();
		root.setWidthFull();
		root.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)");

		root.add(rules());
		if (catalog.size() > 1) {
			root.add(downloadAll());
		}
		if (catalog.size() > FILTER_THRESHOLD) {
			root.add(filterField());
		}

		cards.setWidthFull();
		cards.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)")
				.set("grid-template-columns", "repeat(auto-fill, minmax(22rem, 1fr))");
		emptyMessage.setVisible(false);
		emptyMessage.addClassName(LumoUtility.TextColor.SECONDARY);
		root.add(cards, emptyMessage);

		show(catalog.getEntries());
	}

	/**
	 * Show only the imports whose name, description or column headings contain the given text.
	 *
	 * @param filter the text to match; blank shows everything
	 */
	public void filter(String filter) {
		final String needle = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
		if (needle.isEmpty()) {
			show(catalog.getEntries());
			return;
		}
		show(catalog.getEntries().stream().filter(entry -> matches(entry, needle)).toList());
	}

	// =========================================================================

	private void show(List<Entry> entries) {
		cards.removeAll();
		entries.forEach(entry -> cards.add(card(entry)));
		emptyMessage.setVisible(entries.isEmpty());
	}

	private static boolean matches(Entry entry, String needle) {
		final ImportSchema schema = entry.getSchema();
		if (schema.getEntityLabel().toLowerCase(Locale.ROOT).contains(needle)
				|| entry.getDescription().toLowerCase(Locale.ROOT).contains(needle)) {
			return true;
		}
		// matching column headings as well means "the file with a VAT number in it" is findable
		return schema.getHeaders().stream().anyMatch(header -> header.toLowerCase(Locale.ROOT).contains(needle));
	}

	private TextField filterField() {
		final TextField field = new TextField();
		field.setPlaceholder("Search imports…");
		field.setAriaLabel("Search imports");
		field.setClearButtonVisible(true);
		field.setValueChangeMode(com.vaadin.flow.data.value.ValueChangeMode.LAZY);
		field.addValueChangeListener(event -> filter(event.getValue()));
		field.setWidth("20rem");
		return field;
	}

	private Div rules() {
		final Div block = new Div();
		block.getStyle().set("display", "grid").set("gap", "var(--lumo-space-xs)");
		block.add(SchemaPreview.rules(List.of(
				"Every template already contains the exact header row, one example row, and a sheet "
						+ "explaining what each column accepts.",
				"Delete the example row before uploading; keep the header row exactly as it is.",
				"Column order does not matter and extra columns are ignored, so you can keep your own "
						+ "working columns in the file.",
				"Every import is all or nothing: if a single row is wrong, nothing is imported and you "
						+ "are told which row to correct.")));
		return block;
	}

	private Div downloadAll() {
		final Div row = new Div();
		row.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("align-items", "center")
				.set("gap", "var(--lumo-space-s)");
		final Span label = new Span("Need everything at once?");
		label.addClassName(LumoUtility.TextColor.SECONDARY);
		row.add(label,
				BulkIoDownloads.archiveLink(catalog.getSchemas(), TabularFormat.xlsx(),
						"Download all Excel templates (.zip)", true),
				BulkIoDownloads.archiveLink(catalog.getSchemas(), TabularFormat.csv(),
						"Download all CSV templates (.zip)", false));
		return row;
	}

	private Div card(Entry entry) {
		final ImportSchema schema = entry.getSchema();

		final Div card = new Div();
		card.getElement().setAttribute("data-import-key", entry.getKey());
		card.getStyle().set("display", "grid").set("gap", "var(--lumo-space-xs)")
				.set("border", "1px solid var(--lumo-contrast-10pct)")
				.set("border-radius", "var(--lumo-border-radius-l)").set("padding", "var(--lumo-space-m)")
				.set("background", "var(--lumo-base-color)");

		final H3 title = new H3(schema.getEntityLabel());
		title.getStyle().set("margin", "0").set("font-size", "var(--lumo-font-size-l)");

		final Paragraph description = new Paragraph(entry.getDescription());
		description.getStyle().set("margin", "0");

		card.add(title, description, summary(entry));
		entry.getUsedOn().ifPresent(usedOn -> {
			final Span where = new Span("Imported from: " + usedOn);
			where.addClassName(LumoUtility.TextColor.SECONDARY);
			where.getStyle().set("font-size", "var(--lumo-font-size-s)");
			card.add(where);
		});

		final Div downloads = new Div(
				BulkIoDownloads.templateLink(schema, TabularFormat.xlsx(), "Excel template (.xlsx)"),
				BulkIoDownloads.templateLink(schema, TabularFormat.csv(), "CSV template (.csv)"));
		downloads.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("gap", "var(--lumo-space-s)")
				.set("margin-top", "var(--lumo-space-xs)");

		card.add(downloads, SchemaPreview.formatPanel(schema, "Show the required file format", true));
		return card;
	}

	private static Span summary(Entry entry) {
		final int columns = entry.getSchema().getColumns().size();
		final long required = entry.getRequiredColumnCount();
		final Span span = new Span(columns + " column(s), " + required + " of them required");
		span.addClassName(LumoUtility.TextColor.SECONDARY);
		span.getStyle().set("font-size", "var(--lumo-font-size-s)");
		return span;
	}

}
