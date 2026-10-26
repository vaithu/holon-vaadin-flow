/*
 * Copyright 2016-2017 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.holonplatform.vaadin.flow.pdf.generator.layout;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.openpdf.text.Element;

import com.holonplatform.vaadin.flow.pdf.generator.template.QrPanel;

/**
 * What a business document says, with no opinion on how it looks.
 *
 * <p>
 * Nearly every document a CRM, invoicing, billing or accounting application prints shares one
 * spine: a title and a reference, a handful of dated metadata, one or two party blocks, a table, a
 * few totals, some closing notes and sometimes a payment QR code. An invoice, a receipt, a
 * statement, a voucher, a dunning letter and a trial balance differ in <em>wording and
 * arithmetic</em>, not in structure.
 *
 * <p>
 * A {@link PdfDocument} describes itself as one of these, and every bundled visual style then
 * renders it. That is why adding a document type costs one record and one
 * {@link PdfDocument#describe(DocumentContext)} method rather than one layout class per style.
 *
 * @param title the headline, e.g. {@code "TAX INVOICE"} or {@code "RECEIPT"}, not <code>null</code>
 * @param reference the document identifier shown under the title, not <code>null</code>
 * @param meta the dated / short metadata pairs, not <code>null</code>
 * @param parties the addressed party blocks, not <code>null</code>
 * @param table the document body, may be <code>null</code> for a document that is pure prose
 * @param totals the closing figures, not <code>null</code>
 * @param notes the closing prose lines, not <code>null</code>
 * @param qr an optional payment QR panel, may be <code>null</code>
 *
 * @since 12.0.1
 */
public record DocumentView(String title, String reference, List<Meta> meta, List<Party> parties, Table table,
		List<Total> totals, List<String> notes, QrPanel qr) implements Serializable {

	public DocumentView {
		Objects.requireNonNull(title, "Document title must not be null");
		reference = (reference == null) ? "" : reference;
		meta = copy(meta);
		parties = copy(parties);
		totals = copy(totals);
		notes = copy(notes);
	}

	private static <E> List<E> copy(List<E> values) {
		return (values == null) ? List.of() : List.copyOf(values);
	}

	/**
	 * Gets a builder for a document view.
	 * @param title the headline, not <code>null</code>
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder titled(String title) {
		return new Builder(title);
	}

	/** Horizontal alignment of a table column. */
	public enum Align {

		LEFT(Element.ALIGN_LEFT), CENTER(Element.ALIGN_CENTER), RIGHT(Element.ALIGN_RIGHT);

		private final int openPdfConstant;

		Align(int openPdfConstant) {
			this.openPdfConstant = openPdfConstant;
		}

		/**
		 * Gets the matching OpenPDF alignment constant.
		 * @return the OpenPDF {@link Element} alignment constant
		 */
		public int openPdf() {
			return openPdfConstant;
		}
	}

	/**
	 * A short labelled value shown near the title, typically a date.
	 * @param label the caption, not <code>null</code>
	 * @param value the value, not <code>null</code>
	 */
	public record Meta(String label, String value) implements Serializable {

		public Meta {
			Objects.requireNonNull(label, "Meta label must not be null");
			value = (value == null) ? "—" : value;
		}
	}

	/**
	 * An addressed party, such as the bill-to customer or the ship-to site.
	 * @param caption the block caption, e.g. {@code "BILL TO"}, not <code>null</code>
	 * @param name the party name, not <code>null</code>
	 * @param lines the address lines, not <code>null</code>
	 */
	public record Party(String caption, String name, List<String> lines) implements Serializable {

		public Party {
			Objects.requireNonNull(caption, "Party caption must not be null");
			Objects.requireNonNull(name, "Party name must not be null");
			lines = copy(lines);
		}

		/**
		 * Creates a party block from an inline address.
		 * @param caption the block caption, not <code>null</code>
		 * @param name the party name, not <code>null</code>
		 * @param lines the address lines
		 * @return the party block
		 */
		public static Party of(String caption, String name, String... lines) {
			return new Party(caption, name, Arrays.asList(lines));
		}
	}

	/**
	 * A table column.
	 * @param heading the column heading, not <code>null</code>
	 * @param weight the relative width, must be positive
	 * @param align the horizontal alignment of both heading and cells, not <code>null</code>
	 */
	public record Column(String heading, float weight, Align align) implements Serializable {

		public Column {
			Objects.requireNonNull(heading, "Column heading must not be null");
			Objects.requireNonNull(align, "Column alignment must not be null");
			if (weight <= 0) {
				throw new IllegalArgumentException("Column weight must be positive, got " + weight);
			}
		}

		/**
		 * Creates a left-aligned column.
		 * @param heading the column heading, not <code>null</code>
		 * @param weight the relative width, must be positive
		 * @return the column
		 */
		public static Column text(String heading, float weight) {
			return new Column(heading, weight, Align.LEFT);
		}

		/**
		 * Creates a right-aligned column, the usual choice for amounts.
		 * @param heading the column heading, not <code>null</code>
		 * @param weight the relative width, must be positive
		 * @return the column
		 */
		public static Column amount(String heading, float weight) {
			return new Column(heading, weight, Align.RIGHT);
		}
	}

	/**
	 * A table row.
	 * @param cells one value per column, not <code>null</code>
	 * @param emphasised <code>true</code> to draw the row in bold, e.g. a carried-forward balance
	 */
	public record Row(List<String> cells, boolean emphasised) implements Serializable {

		public Row {
			cells = copy(cells);
		}

		/**
		 * Creates a plain row.
		 * @param cells one value per column
		 * @return the row
		 */
		public static Row of(String... cells) {
			return new Row(Arrays.asList(cells), false);
		}

		/**
		 * Creates a bold row, for an in-table subtotal or carried-forward balance.
		 * @param cells one value per column
		 * @return the row
		 */
		public static Row emphasised(String... cells) {
			return new Row(Arrays.asList(cells), true);
		}
	}

	/**
	 * The document body.
	 * @param columns the column definitions, not <code>null</code> and not empty
	 * @param rows the rows, not <code>null</code>
	 * @param emphasiseLastColumn <code>true</code> to draw the last cell of every row in bold,
	 *        which reads well when that column is the single headline figure of the row — a line
	 *        total, say. Set it to <code>false</code> for tables whose last column is one peer
	 *        among several, such as the debit and credit columns of a trial balance.
	 */
	public record Table(List<Column> columns, List<Row> rows, boolean emphasiseLastColumn) implements Serializable {

		/**
		 * Constructor emphasising the last column.
		 * @param columns the column definitions, not <code>null</code> and not empty
		 * @param rows the rows, not <code>null</code>
		 */
		public Table(List<Column> columns, List<Row> rows) {
			this(columns, rows, true);
		}

		public Table {
			columns = copy(columns);
			rows = copy(rows);
			if (columns.isEmpty()) {
				throw new IllegalArgumentException("A table must declare at least one column");
			}
			int width = columns.size();
			for (Row row : rows) {
				if (row.cells().size() != width) {
					throw new IllegalArgumentException("Expected " + width + " cells per row to match the columns, got "
							+ row.cells().size() + ": " + row.cells());
				}
			}
		}

		/**
		 * Gets the relative column widths, for an OpenPDF table.
		 * @return the relative widths, never <code>null</code>
		 */
		public float[] widths() {
			float[] widths = new float[columns.size()];
			for (int i = 0; i < widths.length; i++) {
				widths[i] = columns.get(i).weight();
			}
			return widths;
		}
	}

	/**
	 * A closing figure.
	 * @param label the caption, not <code>null</code>
	 * @param value the formatted amount, not <code>null</code>
	 * @param emphasised <code>true</code> for the headline figure, which is drawn in the accent
	 *        colour; at most one total should set this
	 */
	public record Total(String label, String value, boolean emphasised) implements Serializable {

		public Total {
			Objects.requireNonNull(label, "Total label must not be null");
			Objects.requireNonNull(value, "Total value must not be null");
		}
	}

	/** Builder for a {@link DocumentView}. */
	public static final class Builder {

		private final String title;
		private String reference = "";
		private final List<Meta> meta = new ArrayList<>();
		private final List<Party> parties = new ArrayList<>();
		private Table table;
		private final List<Total> totals = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();
		private QrPanel qr;

		private Builder(String title) {
			this.title = Objects.requireNonNull(title, "Document title must not be null");
		}

		/**
		 * Sets the document identifier shown under the title.
		 * @param reference the reference, may be <code>null</code>
		 * @return this builder
		 */
		public Builder reference(String reference) {
			this.reference = reference;
			return this;
		}

		/**
		 * Adds a labelled metadata value. A <code>null</code> value is rendered as an em dash, so a
		 * caller never has to branch on a missing date.
		 * @param label the caption, not <code>null</code>
		 * @param value the value, may be <code>null</code>
		 * @return this builder
		 */
		public Builder meta(String label, String value) {
			this.meta.add(new Meta(label, value));
			return this;
		}

		/**
		 * Adds an addressed party block.
		 * @param caption the block caption, not <code>null</code>
		 * @param name the party name, not <code>null</code>
		 * @param lines the address lines, not <code>null</code>
		 * @return this builder
		 */
		public Builder party(String caption, String name, List<String> lines) {
			this.parties.add(new Party(caption, name, lines));
			return this;
		}

		/**
		 * Adds an addressed party block, ignoring a <code>null</code> party.
		 * @param party the party block, may be <code>null</code>
		 * @return this builder
		 */
		public Builder party(Party party) {
			if (party != null) {
				this.parties.add(party);
			}
			return this;
		}

		/**
		 * Sets the document body.
		 * @param columns the column definitions, not <code>null</code> and not empty
		 * @param rows the rows, not <code>null</code>
		 * @return this builder
		 */
		public Builder table(List<Column> columns, List<Row> rows) {
			this.table = new Table(columns, rows);
			return this;
		}

		/**
		 * Sets the document body, choosing whether the last column carries the row's headline
		 * figure.
		 * @param columns the column definitions, not <code>null</code> and not empty
		 * @param rows the rows, not <code>null</code>
		 * @param emphasiseLastColumn <code>false</code> when the last column is one peer among
		 *        several rather than the row's headline figure
		 * @return this builder
		 */
		public Builder table(List<Column> columns, List<Row> rows, boolean emphasiseLastColumn) {
			this.table = new Table(columns, rows, emphasiseLastColumn);
			return this;
		}

		/**
		 * Adds a closing figure.
		 * @param label the caption, not <code>null</code>
		 * @param value the formatted amount, not <code>null</code>
		 * @return this builder
		 */
		public Builder total(String label, String value) {
			this.totals.add(new Total(label, value, false));
			return this;
		}

		/**
		 * Adds the headline closing figure, drawn in the tenant accent colour.
		 * @param label the caption, not <code>null</code>
		 * @param value the formatted amount, not <code>null</code>
		 * @return this builder
		 */
		public Builder grandTotal(String label, String value) {
			this.totals.add(new Total(label, value, true));
			return this;
		}

		/**
		 * Adds a closing prose line, ignoring a blank one.
		 * @param note the note, may be <code>null</code> or blank
		 * @return this builder
		 */
		public Builder note(String note) {
			if (note != null && !note.isBlank()) {
				this.notes.add(note);
			}
			return this;
		}

		/**
		 * Sets the payment QR panel.
		 * @param qr the panel, may be <code>null</code>
		 * @return this builder
		 */
		public Builder qr(QrPanel qr) {
			this.qr = qr;
			return this;
		}

		/**
		 * Builds the view.
		 * @return a new immutable {@link DocumentView}
		 */
		public DocumentView build() {
			return new DocumentView(title, reference, meta, parties, table, totals, notes, qr);
		}
	}
}
