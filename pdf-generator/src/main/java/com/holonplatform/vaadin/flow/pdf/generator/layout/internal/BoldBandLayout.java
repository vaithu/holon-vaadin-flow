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

import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;
import com.holonplatform.vaadin.flow.pdf.generator.template.PdfPrimitives;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;
import com.holonplatform.vaadin.flow.pdf.generator.template.ThemePalette;

/**
 * A loud, brand-forward style: a full-width accent band at the top, a boxed party panel and an
 * oversized headline total.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public class BoldBandLayout<T extends PdfDocument> extends AbstractDocumentLayout<T> {

	/** The id this style registers under. */
	public static final String TEMPLATE_ID = "bold";

	private static final Color PANEL = new Color(0xF5, 0xF7, 0xFA);

	@Override
	public String id() {
		return TEMPLATE_ID;
	}

	@Override
	public String displayName() {
		return "Bold";
	}

	@Override
	public String description() {
		return "Full-width brand band, contrasting items, big TOTAL row.";
	}

	@Override
	public String previewAsset() {
		return "/META-INF/holon/pdf-generator/templates/bold-preview.svg";
	}

	@Override
	protected void renderView(Document document, DocumentView view, RenderContext<T> context) throws Exception {
		TenantTheme theme = context.theme();
		Color accent = ThemePalette.asBase(theme.accentColor());
		Color onAccent = ThemePalette.contrastingText(accent);
		Color text = ThemePalette.asBase(theme.textColor());

		renderBand(document, theme, context, accent, onAccent);
		renderTitle(document, view, context, accent, text);
		renderParties(document, view, context, accent);

		if (view.table() != null) {
			LayoutParts.filledTable(document, view.table(), context, accent, text, accent, null);
		}
		renderTotals(document, view, context, accent, onAccent, text);

		LayoutParts.qr(document, view, context, accent, Element.ALIGN_CENTER, true);
		LayoutParts.notes(document, view.notes(), context, context.fonts().bold(10), Element.ALIGN_CENTER);
	}

	private void renderBand(Document document, TenantTheme theme, RenderContext<T> context, Color accent,
			Color onAccent) throws Exception {
		PdfPTable band = new PdfPTable(new float[] { 1f, 1.2f });
		band.setWidthPercentage(100);
		band.setSpacingAfter(14f);
		band.getDefaultCell().setBorder(Rectangle.NO_BORDER);

		PdfPCell left = PdfPrimitives.borderlessCell();
		left.setBackgroundColor(accent);
		left.setPadding(14f);
		if (theme.hasLogo()) {
			Image logo = Image.getInstance(theme.logoBytes());
			logo.scaleToFit(120f, 50f);
			left.addElement(logo);
		} else {
			left.addElement(new Paragraph(PdfPrimitives.monogram(theme.displayName()),
					new Font(context.fonts().bold().getBaseFont(), 32, Font.BOLD, onAccent)));
		}
		band.addCell(left);

		PdfPCell right = PdfPrimitives.borderlessCell();
		right.setBackgroundColor(accent);
		right.setHorizontalAlignment(Element.ALIGN_RIGHT);
		right.setVerticalAlignment(Element.ALIGN_MIDDLE);
		right.setPadding(14f);
		right.addElement(PdfPrimitives.rightPara(theme.displayName(),
				new Font(context.fonts().bold().getBaseFont(), 20, Font.BOLD, onAccent)));
		if (!theme.tagline().isBlank()) {
			right.addElement(PdfPrimitives.rightPara(theme.tagline(),
					new Font(context.fonts().regular().getBaseFont(), 10, Font.NORMAL, onAccent)));
		}
		band.addCell(right);
		document.add(band);
	}

	private void renderTitle(Document document, DocumentView view, RenderContext<T> context, Color accent, Color text) {
		Paragraph title = new Paragraph(view.title(), context.fonts().bold(24));
		title.setSpacingAfter(0);
		document.add(title);

		Paragraph reference = new Paragraph(view.reference(), context.fonts().regular(11));
		reference.setSpacingAfter(8);
		document.add(reference);

		if (view.meta().isEmpty()) {
			return;
		}
		float[] widths = new float[view.meta().size()];
		java.util.Arrays.fill(widths, 1f);
		PdfPTable meta = new PdfPTable(widths);
		meta.setWidthPercentage(Math.min(100f, 22f * view.meta().size()));
		meta.setHorizontalAlignment(Element.ALIGN_LEFT);
		meta.setSpacingAfter(14f);
		for (DocumentView.Meta entry : view.meta()) {
			meta.addCell(labelCell(entry.label(), accent, context));
		}
		for (DocumentView.Meta entry : view.meta()) {
			meta.addCell(valueCell(entry.value(), text, context));
		}
		document.add(meta);
	}

	private void renderParties(Document document, DocumentView view, RenderContext<T> context, Color accent) {
		if (view.parties().isEmpty()) {
			return;
		}
		PdfPTable box = new PdfPTable(1);
		box.setWidthPercentage(50);
		box.setHorizontalAlignment(Element.ALIGN_LEFT);
		box.setSpacingAfter(14f);

		PdfPCell panel = PdfPrimitives.borderlessCell();
		panel.setBackgroundColor(PANEL);
		panel.setBorderColor(accent);
		panel.setBorderWidthLeft(4f);
		panel.setPadding(10f);
		boolean first = true;
		for (DocumentView.Party party : view.parties()) {
			if (!first) {
				panel.addElement(PdfPrimitives.spacer(8));
			}
			panel.addElement(new Paragraph(party.caption(), context.fonts().bold(8)));
			panel.addElement(new Paragraph(party.name(), context.fonts().bold(11)));
			for (String line : party.lines()) {
				panel.addElement(new Paragraph(line, context.fonts().regular(9)));
			}
			first = false;
		}
		box.addCell(panel);
		document.add(box);
	}

	private void renderTotals(Document document, DocumentView view, RenderContext<T> context, Color accent,
			Color onAccent, Color text) {
		if (view.totals().isEmpty()) {
			return;
		}
		PdfPTable totals = new PdfPTable(new float[] { 1.4f, 1f });
		totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
		totals.setWidthPercentage(45);
		totals.setSpacingBefore(0);

		boolean striped = false;
		Font headline = new Font(context.fonts().bold().getBaseFont(), 14, Font.BOLD, onAccent);
		for (DocumentView.Total total : view.totals()) {
			if (total.emphasised()) {
				totals.addCell(bigTotalCell(new Phrase(total.label(), headline), Element.ALIGN_LEFT, accent));
				totals.addCell(bigTotalCell(new Phrase(total.value(), headline), Element.ALIGN_RIGHT, accent));
			} else {
				PdfPrimitives.totalRow(totals, context.fonts(), total.label(), total.value(),
						striped ? PANEL : Color.WHITE, text, false, accent);
				striped = !striped;
			}
		}
		document.add(totals);
	}

	private static PdfPCell bigTotalCell(Phrase phrase, int alignment, Color accent) {
		PdfPCell cell = new PdfPCell(phrase);
		cell.setBackgroundColor(accent);
		cell.setBorderColor(accent);
		cell.setHorizontalAlignment(alignment);
		cell.setPadding(10f);
		return cell;
	}

	private PdfPCell labelCell(String label, Color accent, RenderContext<T> context) {
		Font font = new Font(context.fonts().regular().getBaseFont(), 8, Font.NORMAL, accent);
		PdfPCell cell = new PdfPCell(new Phrase(label.toUpperCase(Locale.ROOT), font));
		cell.setHorizontalAlignment(Element.ALIGN_LEFT);
		cell.setBorder(Rectangle.LEFT | Rectangle.RIGHT | Rectangle.TOP);
		cell.setBorderWidthTop(2f);
		cell.setBorderColorTop(accent);
		cell.setPaddingTop(4);
		cell.setPaddingBottom(2);
		cell.setPaddingLeft(0);
		return cell;
	}

	private PdfPCell valueCell(String value, Color text, RenderContext<T> context) {
		PdfPCell cell = new PdfPCell(
				new Phrase(value, new Font(context.fonts().bold().getBaseFont(), 11, Font.BOLD, text)));
		cell.setHorizontalAlignment(Element.ALIGN_LEFT);
		cell.setBorder(Rectangle.LEFT | Rectangle.RIGHT);
		cell.setPaddingBottom(6);
		cell.setPaddingLeft(0);
		return cell;
	}
}
