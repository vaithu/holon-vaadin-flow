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
import java.time.format.DateTimeFormatter;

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

import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

/**
 * A centered letterhead layout with double rules and conservative typography â€” a classic
 * accountant's invoice rather than a dashboard export.
 *
 * @since 12.0.1
 */
public class ClassicCentered implements InvoiceTemplate {

	/** The id this template registers under. */
	public static final String TEMPLATE_ID = "classic";

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMMM d, yyyy");
	private static final Color BORDER = new Color(225, 228, 232);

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
	public void render(Document document, Invoice invoice, TenantTheme theme, RenderContext context) throws Exception {
		Color accent = ThemePalette.asBase(theme.accentColor());
		Color text = ThemePalette.asBase(theme.textColor());
		Color muted = ThemePalette.asBase(theme.mutedColor());

		renderLetterhead(document, theme, context);
		doubleRule(document, accent);
		document.add(PdfPrimitives.spacer(8));

		Paragraph title = new Paragraph(invoice.title() + "  " + invoice.number(), context.fonts().bold(28));
		title.setAlignment(Element.ALIGN_CENTER);
		title.setSpacingAfter(12);
		document.add(title);

		String dueLabel = invoice.isQuotation() ? "Valid until " : "Due ";
		Paragraph dates = new Paragraph("Issue date " + invoice.issueDate().format(DATE)
				+ (invoice.dueDate() != null ? "    Â·    " + dueLabel + invoice.dueDate().format(DATE) : ""),
				context.fonts().regular(10));
		dates.setAlignment(Element.ALIGN_CENTER);
		document.add(dates);

		doubleRule(document, accent);
		document.add(PdfPrimitives.spacer(20));

		renderBillTo(document, invoice, context);
		renderItems(document, invoice, context, text, muted);
		renderTotals(document, invoice, context, text);

		PaymentQr.resolve(context).ifPresent(qr -> {
			PdfPTable panel = QrPrimitives.captionedQrPanel(qr, context.fonts(), BORDER, true);
			panel.setHorizontalAlignment(Element.ALIGN_CENTER);
			document.add(panel);
		});

		if (invoice.isQuotation()) {
			document.add(PdfPrimitives.spacer(20));
			doubleRule(document, accent);
			document.add(PdfPrimitives.spacer(6));
			Paragraph thanks = new Paragraph(
					"We appreciate your consideration. This quotation is valid for 30 days.",
					context.fonts().italic(10));
			thanks.setAlignment(Element.ALIGN_CENTER);
			document.add(thanks);
		}
	}

	private void renderLetterhead(Document document, TenantTheme theme, RenderContext context) throws Exception {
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

	private void renderBillTo(Document document, Invoice invoice, RenderContext context) {
		Paragraph billTitle = new Paragraph("BILL TO", context.fonts().bold(8));
		billTitle.setAlignment(Element.ALIGN_CENTER);
		billTitle.setSpacingAfter(2);
		document.add(billTitle);

		Paragraph customer = new Paragraph(invoice.customerName(), context.fonts().bold(12));
		customer.setAlignment(Element.ALIGN_CENTER);
		customer.setSpacingAfter(2);
		document.add(customer);

		for (String line : invoice.customerAddress()) {
			Paragraph paragraph = new Paragraph(line, context.fonts().regular(10));
			paragraph.setAlignment(Element.ALIGN_CENTER);
			paragraph.setSpacingAfter(0);
			document.add(paragraph);
		}
		document.add(PdfPrimitives.spacer(16));
	}

	private void renderItems(Document document, Invoice invoice, RenderContext context, Color text, Color muted) {
		PdfPTable items = new PdfPTable(new float[] { 5f, 1f, 1.6f, 1.6f });
		items.setWidthPercentage(100);
		addRuledHeader(items, context, muted);
		for (Invoice.LineItem item : invoice.items()) {
			PdfPrimitives.bodyRow(items, context.fonts(), text, BORDER, Color.WHITE, item.description(),
					String.valueOf(item.quantity()), context.currency().format(item.unitPrice()),
					context.currency().format(item.lineTotal()), true);
		}
		document.add(items);
		document.add(PdfPrimitives.spacer(8));
	}

	private void renderTotals(Document document, Invoice invoice, RenderContext context, Color text) {
		PdfPTable totals = new PdfPTable(new float[] { 1.4f, 1f });
		totals.setHorizontalAlignment(Element.ALIGN_CENTER);
		totals.setWidthPercentage(45);
		totals.setSpacingBefore(0);
		PdfPrimitives.totalRow(totals, context.fonts(), "Subtotal", context.currency().format(invoice.subtotal()),
				Color.WHITE, text, false, BORDER);
		PdfPrimitives.totalRow(totals, context.fonts(), context.formatTaxLabel(),
				context.currency().format(invoice.taxAmount()), Color.WHITE, text, false, BORDER);
		PdfPrimitives.totalRow(totals, context.fonts(), "TOTAL", context.currency().format(invoice.total()),
				Color.WHITE, text, true, BORDER);
		document.add(totals);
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

	private void addRuledHeader(PdfPTable table, RenderContext context, Color color) {
		Font font = new Font(context.fonts().bold().getBaseFont(), 10, Font.BOLD, color);
		String[] headings = { "DESCRIPTION", "QTY", "UNIT PRICE", "AMOUNT" };
		int[] alignments = { Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT };
		for (int i = 0; i < headings.length; i++) {
			PdfPCell cell = new PdfPCell(new Phrase(headings[i], font));
			cell.setHorizontalAlignment(alignments[i]);
			cell.setBorder(Rectangle.NO_BORDER);
			cell.setBorderWidthBottom(1f);
			cell.setBorderColorBottom(color);
			cell.setPaddingTop(6f);
			cell.setPaddingBottom(6f);
			cell.setPaddingLeft(0);
			cell.setPaddingRight(0);
			table.addCell(cell);
		}
	}
}
