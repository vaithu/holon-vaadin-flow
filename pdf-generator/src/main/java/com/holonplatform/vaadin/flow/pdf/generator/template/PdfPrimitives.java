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
package com.holonplatform.vaadin.flow.pdf.generator.template;

import java.awt.Color;
import java.util.Locale;

import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

/**
 * OpenPDF layout primitives shared by the bundled templates, and available to custom ones.
 *
 * @since 12.0.1
 */
public final class PdfPrimitives {

	private PdfPrimitives() {
	}

	/**
	 * Creates a right-aligned paragraph.
	 * @param text the text, not <code>null</code>
	 * @param font the font, not <code>null</code>
	 * @return the paragraph
	 */
	public static Paragraph rightPara(String text, Font font) {
		Paragraph paragraph = new Paragraph(text, font);
		paragraph.setAlignment(Element.ALIGN_RIGHT);
		return paragraph;
	}

	/**
	 * Creates a blank paragraph of a fixed height, used as vertical whitespace.
	 * @param points the height in PDF points
	 * @return the spacer paragraph
	 */
	public static Paragraph spacer(float points) {
		Paragraph paragraph = new Paragraph(" ");
		paragraph.setSpacingBefore(0);
		paragraph.setSpacingAfter(0);
		paragraph.setLeading(points);
		return paragraph;
	}

	/**
	 * Creates an empty cell with neither border nor padding.
	 * @return the cell
	 */
	public static PdfPCell borderlessCell() {
		PdfPCell cell = new PdfPCell();
		cell.setBorder(Rectangle.NO_BORDER);
		cell.setPadding(0);
		return cell;
	}

	/**
	 * Creates a left-aligned borderless cell carrying a metadata value.
	 * @param text the text, not <code>null</code>
	 * @param base the font to derive from, not <code>null</code>
	 * @param textColor the text color, not <code>null</code>
	 * @return the cell
	 */
	public static PdfPCell metaValue(String text, Font base, Color textColor) {
		return metaCell(text, base, textColor, Element.ALIGN_LEFT, 4f);
	}

	/**
	 * Creates a right-aligned borderless cell carrying a metadata label.
	 * @param text the text, not <code>null</code>
	 * @param base the font to derive from, not <code>null</code>
	 * @param textColor the text color, not <code>null</code>
	 * @return the cell
	 */
	public static PdfPCell metaLabel(String text, Font base, Color textColor) {
		return metaCell(text, base, textColor, Element.ALIGN_RIGHT, 2f);
	}

	private static PdfPCell metaCell(String text, Font base, Color textColor, int alignment, float padding) {
		Font font = new Font(base.getBaseFont(), base.getSize(), base.getStyle(), textColor);
		PdfPCell cell = new PdfPCell(new Phrase(text, font));
		cell.setBorder(Rectangle.NO_BORDER);
		cell.setPadding(padding);
		cell.setHorizontalAlignment(alignment);
		return cell;
	}

	/**
	 * Appends a filled, borderless header row to a table. The header text color is derived from the
	 * background so that light tenant accent colors stay readable.
	 * @param table the target table, not <code>null</code>
	 * @param background the header background color, not <code>null</code>
	 * @param headings the column headings, not <code>null</code>
	 * @param alignments one OpenPDF alignment constant per heading, not <code>null</code>
	 */
	public static void tintedHeader(PdfPTable table, Color background, String[] headings, int[] alignments) {
		if (headings.length != alignments.length) {
			throw new IllegalArgumentException("Expected one alignment per heading, got " + headings.length
					+ " headings and " + alignments.length + " alignments");
		}
		Font font = new Font(Font.HELVETICA, 10, Font.BOLD, ThemePalette.contrastingText(background));
		for (int i = 0; i < headings.length; i++) {
			PdfPCell cell = new PdfPCell(new Phrase(headings[i], font));
			cell.setHorizontalAlignment(alignments[i]);
			cell.setBackgroundColor(background);
			cell.setPadding(8f);
			cell.setBorder(Rectangle.NO_BORDER);
			table.addCell(cell);
		}
	}

	/**
	 * Appends a body row to a table, one cell per column.
	 * @param table the target table, not <code>null</code>
	 * @param fonts the active typography, not <code>null</code>
	 * @param textColor the text color, not <code>null</code>
	 * @param border the cell border color, not <code>null</code>
	 * @param rowBackground the row background color, not <code>null</code>
	 * @param cells the cell values, not <code>null</code>
	 * @param alignments one OpenPDF alignment constant per cell, not <code>null</code>
	 * @param emphasized whether to print the whole row in bold, e.g. a carried-forward balance
	 * @param boldLastColumn whether to print the trailing column in bold, the usual treatment for
	 *        a line amount
	 */
	public static void bodyRow(PdfPTable table, RenderContext.Fonts fonts, Color textColor, Color border,
			Color rowBackground, String[] cells, int[] alignments, boolean emphasized, boolean boldLastColumn) {
		if (cells.length != alignments.length) {
			throw new IllegalArgumentException("Expected one alignment per cell, got " + cells.length + " cells and "
					+ alignments.length + " alignments");
		}
		for (int i = 0; i < cells.length; i++) {
			boolean bold = emphasized || (boldLastColumn && i == cells.length - 1);
			Font base = bold ? fonts.bold(10) : fonts.regular(10);
			table.addCell(bodyCell(cells[i], base, textColor, alignments[i], rowBackground, border, bold));
		}
	}

	/**
	 * Creates a bordered, filled body cell.
	 * @param text the text, not <code>null</code>
	 * @param base the font to derive from, not <code>null</code>
	 * @param textColor the text color, not <code>null</code>
	 * @param alignment the OpenPDF alignment constant
	 * @param background the background color, not <code>null</code>
	 * @param border the border color, not <code>null</code>
	 * @param bold whether to print the text in bold
	 * @return the cell
	 */
	public static PdfPCell bodyCell(String text, Font base, Color textColor, int alignment, Color background,
			Color border, boolean bold) {
		Font styled = new Font(base.getBaseFont(), base.getSize(), bold ? Font.BOLD : Font.NORMAL, textColor);
		PdfPCell cell = new PdfPCell(new Phrase(text, styled));
		cell.setHorizontalAlignment(alignment);
		cell.setBackgroundColor(background);
		cell.setBorderColor(border);
		cell.setPadding(6f);
		return cell;
	}

	/**
	 * Appends a label / value row to a totals panel.
	 * @param table the target table, not <code>null</code>
	 * @param fonts the active typography, not <code>null</code>
	 * @param label the row label
	 * @param value the formatted amount
	 * @param background the row background color, not <code>null</code>
	 * @param textColor the text color, not <code>null</code>
	 * @param emphasized whether this is the grand-total row
	 * @param border the border color, not <code>null</code>
	 */
	public static void totalRow(PdfPTable table, RenderContext.Fonts fonts, String label, String value,
			Color background, Color textColor, boolean emphasized, Color border) {
		Font font = emphasized ? new Font(fonts.bold().getBaseFont(), 12, Font.BOLD, textColor)
				: new Font(fonts.regular().getBaseFont(), 10, Font.NORMAL, textColor);
		table.addCell(totalCell(label, font, Element.ALIGN_LEFT, background, border));
		table.addCell(totalCell(value, font, Element.ALIGN_RIGHT, background, border));
	}

	private static PdfPCell totalCell(String text, Font font, int alignment, Color background, Color border) {
		PdfPCell cell = new PdfPCell(new Phrase(text, font));
		cell.setHorizontalAlignment(alignment);
		cell.setBackgroundColor(background);
		cell.setBorderColor(border);
		cell.setPadding(8f);
		return cell;
	}

	/**
	 * Gets the first character of a company name, for templates that print a monogram when no logo
	 * is configured.
	 * @param displayName the company display name, may be <code>null</code> or blank
	 * @return the uppercase initial, or {@code "?"} when none can be derived
	 */
	public static String monogram(String displayName) {
		if (displayName == null || displayName.isBlank()) {
			return "?";
		}
		return displayName.strip().substring(0, 1).toUpperCase(Locale.ROOT);
	}
}
