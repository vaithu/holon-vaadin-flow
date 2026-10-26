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

import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

/**
 * A loud, brand-forward layout: a full-width accent band at the top, a boxed bill-to panel and an
 * oversized TOTAL row.
 *
 * @since 12.0.1
 */
public class BoldBand implements InvoiceTemplate {

	/** The id this template registers under. */
	public static final String TEMPLATE_ID = "bold";

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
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
	public void render(Document document, Invoice invoice, TenantTheme theme, RenderContext context) throws Exception {
		Color accent = ThemePalette.asBase(theme.accentColor());
		Color onAccent = ThemePalette.contrastingText(accent);
		Color text = ThemePalette.asBase(theme.textColor());

		renderBand(document, theme, context, accent, onAccent);
		renderTitleAndDates(document, invoice, context, accent, text);
		renderBillTo(document, invoice, context, accent);
		renderItems(document, invoice, context, accent, text);
		renderTotals(document, invoice, context, accent, onAccent, text);

		PaymentQr.resolve(context).ifPresent(qr -> {
			PdfPTable panel = QrPrimitives.captionedQrPanel(qr, context.fonts(), accent, true);
			panel.setHorizontalAlignment(Element.ALIGN_CENTER);
			document.add(panel);
		});

		if (invoice.isQuotation()) {
			document.add(PdfPrimitives.spacer(16));
			Paragraph note = new Paragraph("This quotation is valid for 30 days from the issue date.",
					context.fonts().bold(10));
			note.setAlignment(Element.ALIGN_CENTER);
			document.add(note);
		}
	}

	private void renderBand(Document document, TenantTheme theme, RenderContext context, Color accent, Color onAccent)
			throws Exception {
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

	private void renderTitleAndDates(Document document, Invoice invoice, RenderContext context, Color accent,
			Color text) {
		Paragraph title = new Paragraph(invoice.title(), context.fonts().bold(24));
		title.setSpacingAfter(0);
		document.add(title);

		Paragraph number = new Paragraph(invoice.number(), context.fonts().regular(11));
		number.setSpacingAfter(8);
		document.add(number);

		PdfPTable dates = new PdfPTable(new float[] { 1f, 1f });
		dates.setWidthPercentage(45);
		dates.setHorizontalAlignment(Element.ALIGN_LEFT);
		dates.setSpacingAfter(14f);
		addDateCell(dates, "Issued", invoice.issueDate().format(DATE), accent, text, context);
		addDateCell(dates, invoice.isQuotation() ? "Valid until" : "Due",
				invoice.dueDate() == null ? "â€”" : invoice.dueDate().format(DATE), accent, text, context);
		document.add(dates);
	}

	private void renderBillTo(Document document, Invoice invoice, RenderContext context, Color accent) {
		PdfPTable billBox = new PdfPTable(1);
		billBox.setWidthPercentage(50);
		billBox.setHorizontalAlignment(Element.ALIGN_LEFT);
		billBox.setSpacingAfter(14f);

		PdfPCell box = PdfPrimitives.borderlessCell();
		box.setBackgroundColor(PANEL);
		box.setBorderColor(accent);
		box.setBorderWidthLeft(4f);
		box.setPadding(10f);
		box.addElement(new Paragraph("BILL TO", context.fonts().bold(8)));
		box.addElement(new Paragraph(invoice.customerName(), context.fonts().bold(11)));
		for (String line : invoice.customerAddress()) {
			box.addElement(new Paragraph(line, context.fonts().regular(9)));
		}
		billBox.addCell(box);
		document.add(billBox);
	}

	private void renderItems(Document document, Invoice invoice, RenderContext context, Color accent, Color text) {
		PdfPTable items = new PdfPTable(new float[] { 5f, 1f, 1.6f, 1.6f });
		items.setWidthPercentage(100);
		items.setSpacingAfter(0);
		PdfPrimitives.tintedHeader(items, accent, new String[] { "Description", "Qty", "Unit price", "Amount" },
				new int[] { Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT });
		for (Invoice.LineItem item : invoice.items()) {
			PdfPrimitives.bodyRow(items, context.fonts(), text, accent, Color.WHITE, item.description(),
					String.valueOf(item.quantity()), context.currency().format(item.unitPrice()),
					context.currency().format(item.lineTotal()), true);
		}
		document.add(items);
		document.add(PdfPrimitives.spacer(6));
	}

	private void renderTotals(Document document, Invoice invoice, RenderContext context, Color accent, Color onAccent,
			Color text) {
		PdfPTable totals = new PdfPTable(new float[] { 1.4f, 1f });
		totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
		totals.setWidthPercentage(45);
		totals.setSpacingBefore(0);
		PdfPrimitives.totalRow(totals, context.fonts(), "Subtotal", context.currency().format(invoice.subtotal()),
				PANEL, text, false, accent);
		PdfPrimitives.totalRow(totals, context.fonts(), context.formatTaxLabel(),
				context.currency().format(invoice.taxAmount()), Color.WHITE, text, false, accent);

		Font totalFont = new Font(context.fonts().bold().getBaseFont(), 14, Font.BOLD, onAccent);
		totals.addCell(bigTotalCell(new Phrase("TOTAL", totalFont), Element.ALIGN_LEFT, accent));
		totals.addCell(bigTotalCell(new Phrase(context.currency().format(invoice.total()), totalFont),
				Element.ALIGN_RIGHT, accent));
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

	private void addDateCell(PdfPTable table, String label, String value, Color accent, Color text,
			RenderContext context) {
		Font labelFont = new Font(context.fonts().regular().getBaseFont(), 8, Font.NORMAL, accent);
		PdfPCell labelCell = new PdfPCell(new Phrase(label.toUpperCase(Locale.ROOT), labelFont));
		labelCell.setHorizontalAlignment(Element.ALIGN_LEFT);
		labelCell.setBorder(Rectangle.LEFT | Rectangle.RIGHT | Rectangle.TOP);
		labelCell.setBorderWidthTop(2f);
		labelCell.setBorderColorTop(accent);
		labelCell.setPaddingTop(4);
		labelCell.setPaddingBottom(2);
		labelCell.setPaddingLeft(0);
		table.addCell(labelCell);

		PdfPCell valueCell = new PdfPCell(
				new Phrase(value, new Font(context.fonts().bold().getBaseFont(), 11, Font.BOLD, text)));
		valueCell.setHorizontalAlignment(Element.ALIGN_LEFT);
		valueCell.setBorder(Rectangle.LEFT | Rectangle.RIGHT);
		valueCell.setPaddingBottom(6);
		valueCell.setPaddingLeft(0);
		table.addCell(valueCell);
	}
}
