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
package com.holonplatform.vaadin.flow.pdf.generator.layout.internal;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;

import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.template.PdfPrimitives;
import com.holonplatform.vaadin.flow.pdf.generator.template.QrPrimitives;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * Drawing routines shared by the bundled visual styles.
 *
 * @since 12.0.1
 */
final class LayoutParts {

	private LayoutParts() {
	}

	static String[] headings(DocumentView.Table table) {
		return table.columns().stream().map(DocumentView.Column::heading).toArray(String[]::new);
	}

	static int[] alignments(DocumentView.Table table) {
		return table.columns().stream().mapToInt(c -> c.align().openPdf()).toArray();
	}

	static String[] cells(DocumentView.Row row) {
		return row.cells().toArray(String[]::new);
	}

	/** Draws a table with a filled header and optional zebra striping. */
	static void filledTable(Document document, DocumentView.Table spec, RenderContext<?> context, Color headerBackground,
			Color text, Color border, Color stripe) {
		PdfPTable table = new PdfPTable(spec.widths());
		table.setWidthPercentage(100);
		table.setSpacingAfter(0);
		PdfPrimitives.tintedHeader(table, headerBackground, headings(spec), alignments(spec));

		int[] alignments = alignments(spec);
		boolean striped = false;
		for (DocumentView.Row row : spec.rows()) {
			Color background = (stripe != null && striped) ? stripe : Color.WHITE;
			PdfPrimitives.bodyRow(table, context.fonts(), text, border, background, cells(row), alignments,
					row.emphasised(), spec.emphasiseLastColumn());
			striped = !striped;
		}
		document.add(table);
		document.add(PdfPrimitives.spacer(6));
	}

	/** Draws a table with no fills: a hairline rule under the headings and borderless rows. */
	static void hairlineTable(Document document, DocumentView.Table spec, RenderContext<?> context, Color text,
			Color muted) {
		PdfPTable table = new PdfPTable(spec.widths());
		table.setWidthPercentage(100);
		table.setSpacingAfter(0);

		Font headingFont = new Font(context.fonts().bold().getBaseFont(), 8, Font.BOLD, muted);
		for (DocumentView.Column column : spec.columns()) {
			PdfPCell cell = new PdfPCell(new Phrase(column.heading().toUpperCase(Locale.ROOT), headingFont));
			cell.setBorder(Rectangle.BOTTOM);
			cell.setBorderColor(muted);
			cell.setBorderWidthBottom(0.5f);
			cell.setHorizontalAlignment(column.align().openPdf());
			cell.setPadding(6f);
			table.addCell(cell);
		}

		for (DocumentView.Row row : spec.rows()) {
			for (int i = 0; i < row.cells().size(); i++) {
				DocumentView.Column column = spec.columns().get(i);
				boolean bold = row.emphasised() || (spec.emphasiseLastColumn() && i == row.cells().size() - 1);
				Font font = new Font(context.fonts().regular().getBaseFont(), 10, bold ? Font.BOLD : Font.NORMAL, text);
				PdfPCell cell = new PdfPCell(new Phrase(row.cells().get(i), font));
				cell.setBorder(Rectangle.NO_BORDER);
				cell.setHorizontalAlignment(column.align().openPdf());
				cell.setPadding(6f);
				table.addCell(cell);
			}
		}
		document.add(table);
		document.add(PdfPrimitives.spacer(6));
	}

	/** Draws the closing figures as a right-aligned panel. */
	static void totals(Document document, List<DocumentView.Total> totals, RenderContext<?> context, Color accent,
			Color onAccent, Color text, Color stripe, Color border, float widthPercentage, int horizontalAlignment) {
		if (totals.isEmpty()) {
			return;
		}
		PdfPTable panel = new PdfPTable(new float[] { 1.4f, 1f });
		panel.setHorizontalAlignment(horizontalAlignment);
		panel.setWidthPercentage(widthPercentage);
		panel.setSpacingBefore(4);

		boolean striped = false;
		for (DocumentView.Total total : totals) {
			if (total.emphasised()) {
				PdfPrimitives.totalRow(panel, context.fonts(), total.label(), total.value(), accent, onAccent, true,
						border);
			} else {
				Color background = (stripe != null && striped) ? stripe : Color.WHITE;
				PdfPrimitives.totalRow(panel, context.fonts(), total.label(), total.value(), background, text, false,
						border);
				striped = !striped;
			}
		}
		document.add(panel);
	}

	/** Draws the closing prose lines. */
	static void notes(Document document, List<String> notes, RenderContext<?> context, Font font, int alignment) {
		if (notes.isEmpty()) {
			return;
		}
		document.add(PdfPrimitives.spacer(14));
		for (String note : notes) {
			Paragraph paragraph = new Paragraph(note, font);
			paragraph.setAlignment(alignment);
			paragraph.setSpacingAfter(2);
			document.add(paragraph);
		}
	}

	/** Draws the payment QR panel, when the document described one. */
	static void qr(Document document, DocumentView view, RenderContext<?> context, Color accent, int alignment,
			boolean framed) {
		if (view.qr() == null) {
			return;
		}
		PdfPTable panel = QrPrimitives.captionedQrPanel(view.qr(), context.fonts(), accent, framed);
		panel.setHorizontalAlignment(alignment);
		document.add(panel);
	}

	/** Draws the addressed party blocks side by side. */
	static void parties(Document document, List<DocumentView.Party> parties, RenderContext<?> context) {
		if (parties.isEmpty()) {
			return;
		}
		float[] widths = new float[parties.size()];
		Arrays.fill(widths, 1f);
		PdfPTable table = new PdfPTable(widths);
		table.setWidthPercentage(100);
		table.setSpacingAfter(14f);

		for (DocumentView.Party party : parties) {
			PdfPCell cell = PdfPrimitives.borderlessCell();
			cell.setPaddingRight(12f);
			Paragraph caption = new Paragraph(party.caption(), context.fonts().bold(8));
			caption.setSpacingAfter(2);
			cell.addElement(caption);
			cell.addElement(new Paragraph(party.name(), context.fonts().bold(11)));
			for (String line : party.lines()) {
				Paragraph address = new Paragraph(line, context.fonts().regular(10));
				address.setSpacingAfter(0);
				cell.addElement(address);
			}
			table.addCell(cell);
		}
		document.add(table);
	}

	/** Draws the labelled metadata values as a right-aligned strip beside the title. */
	static PdfPTable metaStrip(DocumentView view, RenderContext<?> context, Color text, Color muted, Font titleFont) {
		int columns = view.meta().size() + 1;
		float[] widths = new float[columns];
		widths[0] = 2.4f;
		Arrays.fill(widths, 1, columns, 1f);

		PdfPTable meta = new PdfPTable(widths);
		meta.setWidthPercentage(100);
		meta.setSpacingAfter(14f);

		String heading = view.reference().isBlank() ? view.title() : view.title() + "  " + view.reference();
		meta.addCell(PdfPrimitives.metaValue(heading, titleFont, text));
		for (DocumentView.Meta entry : view.meta()) {
			meta.addCell(PdfPrimitives.metaLabel(entry.label(), context.fonts().regular(8), muted));
		}
		if (!view.meta().isEmpty()) {
			meta.addCell(PdfPrimitives.metaValue("", context.fonts().regular(8), text));
			for (DocumentView.Meta entry : view.meta()) {
				meta.addCell(PdfPrimitives.metaValue(entry.value(), context.fonts().regular(11), text));
			}
		}
		return meta;
	}

	/** Draws the masthead: the logo on the left, the company block on the right. */
	static void masthead(Document document, RenderContext<?> context) throws Exception {
		var theme = context.theme();
		PdfPTable header = new PdfPTable(new float[] { 1f, 1.2f });
		header.setWidthPercentage(100);
		header.setSpacingAfter(8f);

		PdfPCell logoCell = PdfPrimitives.borderlessCell();
		logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
		if (theme.hasLogo()) {
			Image logo = Image.getInstance(theme.logoBytes());
			logo.scaleToFit(140f, 60f);
			logoCell.addElement(logo);
		} else {
			logoCell.addElement(new Phrase(" ", context.fonts().regular(9)));
		}
		header.addCell(logoCell);

		PdfPCell companyCell = PdfPrimitives.borderlessCell();
		companyCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
		companyCell.setVerticalAlignment(Element.ALIGN_TOP);
		companyCell.addElement(PdfPrimitives.rightPara(theme.displayName(), context.fonts().bold(18)));
		if (!theme.tagline().isBlank()) {
			companyCell.addElement(PdfPrimitives.rightPara(theme.tagline(), context.fonts().regular(9)));
		}
		header.addCell(companyCell);
		document.add(header);
	}
}
