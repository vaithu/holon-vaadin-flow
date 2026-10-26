package com.iyensoft.vaadin.flow.io.engine;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.format.TabularWriter;
import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Produces the downloadable import template: an empty file with the exact header row the importer
 * expects, one row of valid example values, and a plain-language description of every column.
 *
 * <p>
 * The template is generated from the same {@link ImportSchema} the importer validates against, so
 * it cannot describe a format the importer would reject. Giving the customer this file is the
 * supported way to tell them what format to use — there is no separate specification to keep in
 * step.
 * </p>
 *
 * @since 12.0.1
 */
public final class ImportTemplate {

	private ImportTemplate() {
	}

	/**
	 * Build the file name a template should be offered under.
	 *
	 * @param schema the schema being described
	 * @param format the template format
	 * @return the suggested file name
	 */
	public static String fileName(ImportSchema schema, TabularFormat format) {
		return schema.getEntityLabel().toLowerCase(Locale.ROOT).replace(' ', '-') + "-import-template."
				+ format.getFileExtension();
	}

	/**
	 * Write a template to a stream. The stream is closed by this method.
	 *
	 * @param schema the schema to describe
	 * @param format the output format
	 * @param out the stream to write to
	 * @throws IOException if the output cannot be written
	 */
	public static void write(ImportSchema schema, TabularFormat format, OutputStream out) throws IOException {
		Objects.requireNonNull(schema, "Import schema must not be null");
		Objects.requireNonNull(format, "Format must not be null");
		try (TabularWriter writer = format.createWriter(out)) {
			// guidance first: in CSV it becomes the comment block above the header
			writer.writeGuidance(guidanceTitle(schema), guidanceRows(schema));
			writer.writeHeader(schema.getHeaders());
			writer.writeRow(schema.getExampleRow());
			writer.finish();
		}
	}

	/**
	 * Build the title of the guidance block.
	 *
	 * @param schema the schema being described
	 * @return the title
	 */
	public static String guidanceTitle(ImportSchema schema) {
		return "How to fill in the " + schema.getEntityLabel() + " import file";
	}

	/**
	 * Build the guidance block: the rules that apply to the file as a whole, followed by a table
	 * describing every column.
	 *
	 * @param schema the schema being described
	 * @return the guidance rows, the first of which is the table header
	 */
	public static List<List<String>> guidanceRows(ImportSchema schema) {
		final List<List<String>> rows = new ArrayList<>();
		rows.add(List.of("Keep the header row exactly as it is. Column order does not matter; "
				+ "extra columns are ignored."));
		rows.add(List.of("The import is all or nothing: if one row is wrong, nothing at all is imported "
				+ "and you are told which row to fix."));
		rows.add(List.of("Delete the example row below the header before you upload the file."));
		for (String note : schema.getGeneralNotes()) {
			rows.add(List.of(note));
		}
		rows.add(List.of(""));
		rows.add(List.of("Column", "Required", "Accepted format", "Example", "Notes"));
		for (ImportColumn<?> column : schema.getColumns()) {
			rows.add(List.of(column.getHeader(), column.isRequired() ? "Yes" : "No", column.getFormatHint(),
					column.getExample(), column.getNotes()));
		}
		return rows;
	}

}
