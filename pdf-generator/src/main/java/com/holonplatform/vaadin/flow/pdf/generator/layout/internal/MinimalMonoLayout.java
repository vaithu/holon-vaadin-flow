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
import java.util.List;
import java.util.Locale;

import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.draw.LineSeparator;

import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;
import com.holonplatform.vaadin.flow.pdf.generator.template.PdfPrimitives;
import com.holonplatform.vaadin.flow.pdf.generator.template.QrPrimitives;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * A restrained, monochrome style: no colour blocks, a tiny corner logo, a strict typographic
 * hierarchy and hairline rules only. Intended for accountants, lawyers and auditors.
 *
 * <p>
 * This style deliberately ignores the tenant palette, so its gallery preview is the same for every
 * tenant.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public class MinimalMonoLayout<T extends PdfDocument> extends AbstractDocumentLayout<T> {

	/** The id this style registers under. */
	public static final String TEMPLATE_ID = "minimal";

	private static final Color TEXT = new Color(20, 20, 20);
	private static final Color MUTED = new Color(110, 110, 110);
	private static final Color RULE = new Color(180, 180, 180);

	@Override
	public String id() {
		return TEMPLATE_ID;
	}

	@Override
	public String displayName() {
		return "Minimal";
	}

	@Override
	public String description() {
		return "Monochrome typography, hairline rules, no color blocks.";
	}

	@Override
	public String previewAsset() {
		return "/META-INF/holon/pdf-generator/templates/minimal-preview.svg";
	}

	@Override
	protected void renderView(Document document, DocumentView view, RenderContext<T> context) throws Exception {
		renderHeader(document, context.theme(), context);
		document.add(hairline());
		document.add(PdfPrimitives.spacer(20));

		renderTitle(document, view, context);
		renderPartiesAndMeta(document, view, context);
		document.add(hairline());

		if (view.table() != null) {
			renderTable(document, view.table(), context);
		}
		renderTotals(document, view.totals(), context);

		renderQr(document, view, context);
		LayoutParts.notes(document, view.notes(), context, context.fonts().italic(9), Element.ALIGN_CENTER);
	}

	/** Slim header: a tiny logo (or monogram) beside the company name and tagline. */
	private void renderHeader(Document document, TenantTheme theme, RenderContext<T> context) throws Exception {
		PdfPTable header = new PdfPTable(new float[] { 1f, 4f });
		header.setWidthPercentage(100);
		header.setSpacingAfter(2f);

		PdfPCell mark = PdfPrimitives.borderlessCell();
		mark.setVerticalAlignment(Element.ALIGN_BOTTOM);
		if (theme.hasLogo()) {
			Image logo = Image.getInstance(theme.logoBytes());
			logo.scaleToFit(50f, 24f);
			mark.addElement(logo);
		} else {
			mark.addElement(new Paragraph(PdfPrimitives.monogram(theme.displayName()), context.fonts().bold(28)));
		}
		header.addCell(mark);

		PdfPCell identity = PdfPrimitives.borderlessCell();
		identity.setVerticalAlignment(Element.ALIGN_BOTTOM);
		Paragraph name = new Paragraph(theme.displayName(), context.fonts().bold(10));
		name.setSpacingAfter(0);
		identity.addElement(name);
		if (!theme.tagline().isBlank()) {
			identity.addElement(new Paragraph(theme.tagline(), context.fonts().regular(8)));
		}
		header.addCell(identity);

		document.add(header);
	}

	/** Small document-type label over a large reference. */
	private void renderTitle(Document document, DocumentView view, RenderContext<T> context) {
		Paragraph label = new Paragraph(view.title(), context.fonts().regular(8, Font.NORMAL));
		label.setSpacingAfter(2);
		document.add(label);

		Paragraph reference = new Paragraph(view.reference(), context.fonts().bold(28));
		reference.setSpacingAfter(8);
		document.add(reference);
	}

	/** Parties on the left, metadata right-aligned on the right. */
	private void renderPartiesAndMeta(Document document, DocumentView view, RenderContext<T> context) {
		PdfPTable columns = new PdfPTable(new float[] { 1f, 1f });
		columns.setWidthPercentage(100);
		columns.setSpacingAfter(20f);

		PdfPCell left = PdfPrimitives.borderlessCell();
		boolean first = true;
		for (DocumentView.Party party : view.parties()) {
			if (!first) {
				left.addElement(PdfPrimitives.spacer(8));
			}
			left.addElement(new Paragraph(capitalised(party.caption()), context.fonts().regular(8)));
			Paragraph name = new Paragraph(party.name(), context.fonts().bold(11));
			name.setSpacingAfter(2);
			left.addElement(name);
			for (String line : party.lines()) {
				Paragraph address = new Paragraph(line, context.fonts().regular(9));
				address.setSpacingAfter(0);
				left.addElement(address);
			}
			first = false;
		}
		columns.addCell(left);

		PdfPCell right = PdfPrimitives.borderlessCell();
		right.setHorizontalAlignment(Element.ALIGN_RIGHT);
		for (DocumentView.Meta entry : view.meta()) {
			right.addElement(fieldRow(context, entry.label(), entry.value()));
		}
		columns.addCell(right);

		document.add(columns);
	}

	private void renderTable(Document document, DocumentView.Table spec, RenderContext<T> context) {
		PdfPTable table = new PdfPTable(spec.widths());
		table.setWidthPercentage(100);
		table.setSpacingBefore(8);
		table.setSpacingAfter(8);

		Font headFont = new Font(context.fonts().bold().getBaseFont(), 8, Font.BOLD, MUTED);
		for (DocumentView.Column column : spec.columns()) {
			PdfPCell cell = new PdfPCell(new Phrase(column.heading().toUpperCase(Locale.ROOT), headFont));
			cell.setHorizontalAlignment(column.align().openPdf());
			cell.setBorder(Rectangle.NO_BORDER);
			cell.setBorderWidthBottom(0.5f);
			cell.setBorderColorBottom(MUTED);
			cell.setPaddingTop(6);
			cell.setPaddingBottom(6);
			cell.setPaddingLeft(0);
			cell.setPaddingRight(0);
			table.addCell(cell);
		}

		int[] alignments = LayoutParts.alignments(spec);
		for (DocumentView.Row row : spec.rows()) {
			PdfPrimitives.bodyRow(table, context.fonts(), TEXT, RULE, Color.WHITE, LayoutParts.cells(row), alignments,
					row.emphasised(), false);
		}
		document.add(table);
	}

	private void renderTotals(Document document, List<DocumentView.Total> totals, RenderContext<T> context) {
		if (totals.isEmpty()) {
			return;
		}
		PdfPTable panel = new PdfPTable(new float[] { 1.4f, 1f });
		panel.setHorizontalAlignment(Element.ALIGN_RIGHT);
		panel.setWidthPercentage(45);
		panel.setSpacingBefore(0);
		for (DocumentView.Total total : totals) {
			addQuietRow(panel, context, total.label(), total.value(), total.emphasised());
		}
		document.add(panel);
	}

	/** Centred QR with a single caption line underneath. */
	private void renderQr(Document document, DocumentView view, RenderContext<T> context) {
		if (view.qr() == null) {
			return;
		}
		document.add(PdfPrimitives.spacer(20));

		Image code = QrPrimitives.toImage(view.qr().png(), QrPrimitives.QR_SIZE_PT);
		code.setAlignment(Element.ALIGN_CENTER);
		document.add(code);

		Paragraph caption = new Paragraph(view.qr().headline(), context.fonts().regular(9));
		caption.setAlignment(Element.ALIGN_CENTER);
		document.add(caption);
	}

	private Paragraph fieldRow(RenderContext<T> context, String label, String value) {
		Paragraph row = new Paragraph();
		row.add(new Chunk(capitalised(label) + "  ", context.fonts().regular(8)));
		row.add(new Chunk(value, new Font(context.fonts().bold().getBaseFont(), 10, Font.BOLD, TEXT)));
		return row;
	}

	private void addQuietRow(PdfPTable table, RenderContext<T> context, String label, String value,
			boolean emphasised) {
		Font labelFont = emphasised ? new Font(context.fonts().bold().getBaseFont(), 11, Font.BOLD, TEXT)
				: new Font(context.fonts().regular().getBaseFont(), 9, Font.NORMAL, MUTED);
		Font valueFont = emphasised ? labelFont : new Font(context.fonts().bold().getBaseFont(), 10, Font.BOLD, TEXT);

		table.addCell(quietCell(new Phrase(capitalised(label), labelFont), Element.ALIGN_LEFT));
		table.addCell(quietCell(new Phrase(value, valueFont), Element.ALIGN_RIGHT));
	}

	private static PdfPCell quietCell(Phrase phrase, int alignment) {
		PdfPCell cell = new PdfPCell(phrase);
		cell.setHorizontalAlignment(alignment);
		cell.setBorder(Rectangle.NO_BORDER);
		cell.setBorderWidthTop(0.5f);
		cell.setBorderColorTop(RULE);
		cell.setPaddingTop(6);
		cell.setPaddingBottom(6);
		return cell;
	}

	private static LineSeparator hairline() {
		LineSeparator separator = new LineSeparator();
		separator.setLineColor(RULE);
		separator.setLineWidth(0.5f);
		return separator;
	}

	/** This style prefers sentence case to the shouted captions the other layouts use. */
	private static String capitalised(String caption) {
		if (caption.isBlank()) {
			return caption;
		}
		String lower = caption.toLowerCase(Locale.ROOT);
		return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
	}
}
