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
import java.util.stream.Collectors;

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
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;
import com.holonplatform.vaadin.flow.pdf.generator.template.ThemePalette;

/**
 * A formal style: a centred letterhead between double rules, centred party details and
 * conservative typography.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public class ClassicCenteredLayout<T extends PdfDocument> extends AbstractDocumentLayout<T> {

	/** The id this style registers under. */
	public static final String TEMPLATE_ID = "classic";

	private static final Color BORDER = new Color(210, 214, 218);

	@Override
	public String id() {
		return TEMPLATE_ID;
	}

	@Override
	public String displayName() {
		return "Classic";
	}

	@Override
	public String description() {
		return "Centered letterhead, double rules, conservative typography.";
	}

	@Override
	public String previewAsset() {
		return "/META-INF/holon/pdf-generator/templates/classic-preview.svg";
	}

	@Override
	protected void renderView(Document document, DocumentView view, RenderContext<T> context) throws Exception {
		TenantTheme theme = context.theme();
		Color accent = ThemePalette.asBase(theme.accentColor());
		Color text = ThemePalette.asBase(theme.textColor());
		Color muted = ThemePalette.asBase(theme.mutedColor());

		renderLetterhead(document, theme, context);
		doubleRule(document, accent);
		document.add(PdfPrimitives.spacer(8));

		String heading = view.reference().isBlank() ? view.title() : view.title() + "  " + view.reference();
		Paragraph title = new Paragraph(heading, context.fonts().bold(28));
		title.setAlignment(Element.ALIGN_CENTER);
		title.setSpacingAfter(12);
		document.add(title);

		if (!view.meta().isEmpty()) {
			String line = view.meta().stream().map(m -> m.label() + " " + m.value())
					.collect(Collectors.joining("    ·    "));
			Paragraph meta = new Paragraph(line, context.fonts().regular(10));
			meta.setAlignment(Element.ALIGN_CENTER);
			document.add(meta);
		}

		doubleRule(document, accent);
		document.add(PdfPrimitives.spacer(20));

		renderParties(document, view, context);

		if (view.table() != null) {
			renderTable(document, view.table(), context, text, muted);
		}
		LayoutParts.totals(document, view.totals(), context, Color.WHITE, text, text, null, BORDER, 45f,
				Element.ALIGN_CENTER);

		LayoutParts.qr(document, view, context, BORDER, Element.ALIGN_CENTER, true);

		if (!view.notes().isEmpty()) {
			document.add(PdfPrimitives.spacer(20));
			doubleRule(document, accent);
			document.add(PdfPrimitives.spacer(6));
			LayoutParts.notes(document, view.notes(), context, context.fonts().italic(10), Element.ALIGN_CENTER);
		}
	}

	private void renderLetterhead(Document document, TenantTheme theme, RenderContext<T> context) throws Exception {
		if (theme.hasLogo()) {
			Image logo = Image.getInstance(theme.logoBytes());
			logo.scaleToFit(110f, 50f);
			logo.setAlignment(Element.ALIGN_CENTER);
			Paragraph wrapper = new Paragraph();
			wrapper.add(logo);
			wrapper.setAlignment(Element.ALIGN_CENTER);
			wrapper.setSpacingAfter(4);
			document.add(wrapper);
		}

		Paragraph name = new Paragraph(theme.displayName(), context.fonts().bold(20));
		name.setAlignment(Element.ALIGN_CENTER);
		name.setSpacingAfter(2);
		document.add(name);

		if (!theme.tagline().isBlank()) {
			Paragraph tagline = new Paragraph(theme.tagline(), context.fonts().italic(9));
			tagline.setAlignment(Element.ALIGN_CENTER);
			document.add(tagline);
		}
	}

	private void renderParties(Document document, DocumentView view, RenderContext<T> context) {
		if (view.parties().isEmpty()) {
			return;
		}
		for (DocumentView.Party party : view.parties()) {
			Paragraph caption = new Paragraph(party.caption(), context.fonts().bold(8));
			caption.setAlignment(Element.ALIGN_CENTER);
			caption.setSpacingAfter(2);
			document.add(caption);

			Paragraph name = new Paragraph(party.name(), context.fonts().bold(12));
			name.setAlignment(Element.ALIGN_CENTER);
			name.setSpacingAfter(2);
			document.add(name);

			for (String line : party.lines()) {
				Paragraph address = new Paragraph(line, context.fonts().regular(10));
				address.setAlignment(Element.ALIGN_CENTER);
				address.setSpacingAfter(0);
				document.add(address);
			}
			document.add(PdfPrimitives.spacer(10));
		}
		document.add(PdfPrimitives.spacer(6));
	}

	private void renderTable(Document document, DocumentView.Table spec, RenderContext<T> context, Color text,
			Color muted) {
		PdfPTable table = new PdfPTable(spec.widths());
		table.setWidthPercentage(100);

		Font headingFont = new Font(context.fonts().bold().getBaseFont(), 10, Font.BOLD, muted);
		for (DocumentView.Column column : spec.columns()) {
			PdfPCell cell = new PdfPCell(new Phrase(column.heading().toUpperCase(java.util.Locale.ROOT), headingFont));
			cell.setHorizontalAlignment(column.align().openPdf());
			cell.setBorder(Rectangle.NO_BORDER);
			cell.setBorderWidthBottom(1f);
			cell.setBorderColorBottom(muted);
			cell.setPaddingTop(6f);
			cell.setPaddingBottom(6f);
			cell.setPaddingLeft(0);
			cell.setPaddingRight(0);
			table.addCell(cell);
		}

		int[] alignments = LayoutParts.alignments(spec);
		for (DocumentView.Row row : spec.rows()) {
			PdfPrimitives.bodyRow(table, context.fonts(), text, BORDER, Color.WHITE, LayoutParts.cells(row), alignments,
					row.emphasised(), true);
		}
		document.add(table);
		document.add(PdfPrimitives.spacer(8));
	}

	/** A classic double rule: two hairlines separated by a small gap. */
	private void doubleRule(Document document, Color color) {
		LineSeparator top = new LineSeparator();
		top.setLineColor(color);
		top.setLineWidth(0.5f);
		document.add(top);

		document.add(PdfPrimitives.spacer(3));

		LineSeparator bottom = new LineSeparator();
		bottom.setLineColor(color);
		bottom.setLineWidth(0.5f);
		document.add(bottom);
	}
}
