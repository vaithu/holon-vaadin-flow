package com.iyensoft.vaadin.flow.io.components;

import java.util.List;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.details.DetailsVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeTable;
import com.vaadin.flow.component.html.NativeTableBody;
import com.vaadin.flow.component.html.NativeTableCell;
import com.vaadin.flow.component.html.NativeTableHeader;
import com.vaadin.flow.component.html.NativeTableHeaderCell;
import com.vaadin.flow.component.html.NativeTableRow;
import com.vaadin.flow.component.html.Span;

import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Renders the file format described by an {@link ImportSchema} as something the user can read on
 * screen, before they download or upload anything.
 *
 * <p>
 * The same schema drives the template file, the parser and the exporter, so what is shown here is
 * by construction the format the system actually uses: it cannot fall out of step the way a
 * hand-written specification would.
 * </p>
 */
final class SchemaPreview {

	private SchemaPreview() {
	}

	/**
	 * Build a collapsible panel describing the file layout: the exact header row, one example data
	 * row, and a per-column breakdown of what each value must look like.
	 *
	 * @param schema the schema to describe
	 * @param summary the panel title
	 * @param showRequired whether to show the "Required" column, which only matters for import
	 * @return the panel, collapsed by default
	 */
	static Details formatPanel(ImportSchema schema, String summary, boolean showRequired) {
		final Div body = new Div();
		body.add(caption("The file looks like this"), sampleFile(schema),
				caption("What each column must contain"), columnTable(schema, showRequired));
		final Details details = new Details(summary, body);
		details.addThemeVariants(DetailsVariant.SMALL, DetailsVariant.FILLED);
		details.setWidthFull();
		return details;
	}

	/**
	 * Build a two-row table showing the header row and the example row exactly as they appear in
	 * the file, so the user can compare it against their own spreadsheet at a glance.
	 *
	 * @param schema the schema to describe
	 * @return the sample table
	 */
	static Component sampleFile(ImportSchema schema) {
		final NativeTable table = styledTable();
		final NativeTableHeader header = table.getHead();
		final NativeTableRow headerRow = header.addRow();
		for (String columnHeader : schema.getHeaders()) {
			headerRow.add(headerCell(columnHeader));
		}
		final NativeTableBody tableBody = table.getBody();
		final NativeTableRow exampleRow = tableBody.addRow();
		for (String value : schema.getExampleRow()) {
			exampleRow.add(cell(value));
		}
		return scrollable(table);
	}

	/**
	 * Build the per-column breakdown: the same Column / Required / Accepted format / Example /
	 * Notes table that the downloadable template carries as its guidance block.
	 *
	 * @param schema the schema to describe
	 * @param showRequired whether to include the "Required" column
	 * @return the column table
	 */
	static Component columnTable(ImportSchema schema, boolean showRequired) {
		final NativeTable table = styledTable();
		final NativeTableRow headerRow = table.getHead().addRow();
		headerRow.add(headerCell("Column"));
		if (showRequired) {
			headerRow.add(headerCell("Required"));
		}
		headerRow.add(headerCell("Format"));
		headerRow.add(headerCell("Example"));
		headerRow.add(headerCell("Notes"));

		final NativeTableBody tableBody = table.getBody();
		for (ImportColumn<?> column : schema.getColumns()) {
			final NativeTableRow row = tableBody.addRow();
			row.add(cell(column.getHeader()));
			if (showRequired) {
				row.add(cell(column.isRequired() ? "Yes" : "No"));
			}
			row.add(cell(column.getFormatHint()));
			row.add(cell(column.getExample()));
			row.add(cell(column.getNotes()));
		}
		return scrollable(table);
	}

	/**
	 * Build the list of general rules that apply to the file as a whole.
	 *
	 * @param rules the rules to list
	 * @return the rules block
	 */
	static Component rules(List<String> rules) {
		final Div block = new Div();
		for (String rule : rules) {
			final Div line = new Div(new Span("• " + rule));
			line.getStyle().set("font-size", "var(--lumo-font-size-s)");
			line.getStyle().set("color", "var(--lumo-secondary-text-color)");
			block.add(line);
		}
		return block;
	}

	// =========================================================================

	private static Component caption(String text) {
		final Span span = new Span(text);
		span.getStyle().set("font-size", "var(--lumo-font-size-xs)");
		span.getStyle().set("font-weight", "600");
		span.getStyle().set("text-transform", "uppercase");
		span.getStyle().set("letter-spacing", "0.05em");
		span.getStyle().set("color", "var(--lumo-secondary-text-color)");
		span.getStyle().set("display", "block");
		span.getStyle().set("margin", "var(--lumo-space-s) 0 var(--lumo-space-xs)");
		return span;
	}

	private static NativeTable styledTable() {
		final NativeTable table = new NativeTable();
		table.getStyle().set("border-collapse", "collapse");
		table.getStyle().set("width", "100%");
		table.getStyle().set("font-size", "var(--lumo-font-size-xs)");
		return table;
	}

	private static NativeTableHeaderCell headerCell(String text) {
		final NativeTableHeaderCell cell = new NativeTableHeaderCell();
		cell.setText(text);
		cell.getStyle().set("border", "1px solid var(--lumo-contrast-20pct)");
		cell.getStyle().set("background", "var(--lumo-contrast-5pct)");
		cell.getStyle().set("padding", "var(--lumo-space-xs)");
		cell.getStyle().set("text-align", "left");
		cell.getStyle().set("white-space", "nowrap");
		return cell;
	}

	private static NativeTableCell cell(String text) {
		final NativeTableCell cell = new NativeTableCell();
		cell.setText(text == null ? "" : text);
		cell.getStyle().set("border", "1px solid var(--lumo-contrast-20pct)");
		cell.getStyle().set("padding", "var(--lumo-space-xs)");
		cell.getStyle().set("vertical-align", "top");
		return cell;
	}

	private static Component scrollable(NativeTable table) {
		// the sample row is as wide as the entity has columns, so it has to be allowed to scroll
		// sideways rather than force the dialog wider than the screen
		final Div wrapper = new Div(table);
		wrapper.getStyle().set("overflow-x", "auto");
		wrapper.setWidthFull();
		return wrapper;
	}

}
