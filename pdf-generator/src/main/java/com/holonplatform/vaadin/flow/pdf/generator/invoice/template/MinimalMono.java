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

import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

/**
 * A restrained, monochrome layout: no colour blocks, a tiny corner logo, a strict typographic
 * hierarchy and hairline rules only. Intended for accountants, lawyers and auditors.
 *
 * @since 12.0.1
 */
public class MinimalMono implements InvoiceTemplate {

	/** The id this template registers under. */
	public static final String TEMPLATE_ID = "minimal";

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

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
	public void render(Document document, Invoice invoice, TenantTheme theme, RenderContext context) throws Exception {
		renderHeader(document, theme, context);
		document.add(hairline());
		document.add(PdfPrimitives.spacer(20));

		renderTitle(document, invoice, context);
		renderParties(document, invoice, context);
		document.add(hairline());

		renderItems(document, invoice, context);
		renderTotals(document, invoice, context);

		PaymentQr.resolve(context).ifPresent(qr -> renderPaymentQr(document, qr, context));

		if (invoice.isQuotation()) {
			document.add(PdfPrimitives.spacer(24));
			Paragraph note = new Paragraph("This quotation is valid for 30 days from the issue date.",
					context.fonts().italic(9));
			note.setAlignment(Element.ALIGN_CENTER);
			document.add(note);
		}
	}

	/** Slim header: a tiny logo (or monogram) beside the company name and tagline. */
	private void renderHeader(Document document, TenantTheme theme, RenderContext context) throws Exception {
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

	/** Small document-type label over a large document number. */
	private void renderTitle(Document document, Invoice invoice, RenderContext context) {
		Paragraph label = new Paragraph(invoice.title(), context.fonts().regular(8, Font.NORMAL));
		label.setSpacingAfter(2);
		document.add(label);

		Paragraph number = new Paragraph(invoice.number(), context.fonts().bold(28));
		number.setSpacingAfter(8);
		document.add(number);
	}

	/** Customer on the left, dates and currency right-aligned on the right. */
	private void renderParties(Document document, Invoice invoice, RenderContext context) {
		PdfPTable columns = new PdfPTable(new float[] { 1f, 1f });
		columns.setWidthPercentage(100);
		columns.setSpacingAfter(20f);

		PdfPCell customer = PdfPrimitives.borderlessCell();
		customer.addElement(new Paragraph("To", context.fonts().regular(8)));
		Paragraph name = new Paragraph(invoice.customerName(), context.fonts().bold(11));
		name.setSpacingAfter(2);
		customer.addElement(name);
		for (String line : invoice.customerAddress()) {
			Paragraph address = new Paragraph(line, context.fonts().regular(9));
			address.setSpacingAfter(0);
			customer.addElement(address);
		}
		columns.addCell(customer);

		PdfPCell meta = PdfPrimitives.borderlessCell();
		meta.setHorizontalAlignment(Element.ALIGN_RIGHT);
		meta.addElement(fieldRow(context, "Issued", invoice.issueDate().format(DATE)));
		if (invoice.dueDate() != null) {
			meta.addElement(
					fieldRow(context, invoice.isQuotation() ? "Valid until" : "Due", invoice.dueDate().format(DATE)));
		}
		meta.addElement(fieldRow(context, "Currency", invoice.currency()));
		columns.addCell(meta);

		document.add(columns);
	}

	private void renderItems(Document document, Invoice invoice, RenderContext context) {
		PdfPTable items = new PdfPTable(new float[] { 5f, 1f, 1.6f, 1.6f });
		items.setWidthPercentage(100);
		items.setSpacingBefore(8);
		items.setSpacingAfter(8);

		Font headFont = new Font(context.fonts().bold().getBaseFont(), 8, Font.BOLD, MUTED);
		String[] headings = { "DESCRIPTION", "QTY", "UNIT PRICE", "AMOUNT" };
		int[] alignments = { Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT };
		for (int i = 0; i < headings.length; i++) {
			PdfPCell cell = new PdfPCell(new Phrase(headings[i], headFont));
			cell.setHorizontalAlignment(alignments[i]);
			cell.setBorder(Rectangle.NO_BORDER);
			cell.setBorderWidthBottom(0.5f);
			cell.setBorderColorBottom(MUTED);
			cell.setPaddingTop(6);
			cell.setPaddingBottom(6);
			cell.setPaddingLeft(0);
			cell.setPaddingRight(0);
			items.addCell(cell);
		}

		for (Invoice.LineItem item : invoice.items()) {
			PdfPrimitives.bodyRow(items, context.fonts(), TEXT, RULE, Color.WHITE, item.description(),
					String.valueOf(item.quantity()), context.currency().format(item.unitPrice()),
					context.currency().format(item.lineTotal()), false);
		}
		document.add(items);
	}

	private void renderTotals(Document document, Invoice invoice, RenderContext context) {
		PdfPTable totals = new PdfPTable(new float[] { 1.4f, 1f });
		totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
		totals.setWidthPercentage(45);
		totals.setSpacingBefore(0);

		addQuietRow(totals, context, "Subtotal", context.currency().format(invoice.subtotal()), false);
		addQuietRow(totals, context, context.formatTaxLabel(), context.currency().format(invoice.taxAmount()), false);
		addQuietRow(totals, context, "Total", context.currency().format(invoice.total()), true);

		document.add(totals);
	}

	/** Centred QR with a single caption line underneath. */
	private void renderPaymentQr(Document document, PaymentQr qr, RenderContext context) {
		document.add(PdfPrimitives.spacer(20));

		Image code = QrPrimitives.toImage(qr.png(), QrPrimitives.QR_SIZE_PT);
		code.setAlignment(Element.ALIGN_CENTER);
		document.add(code);

		Paragraph caption = new Paragraph(qr.headline(), context.fonts().regular(9));
		caption.setAlignment(Element.ALIGN_CENTER);
		document.add(caption);
	}

	private Paragraph fieldRow(RenderContext context, String label, String value) {
		Paragraph row = new Paragraph();
		row.add(new Chunk(label + "  ", context.fonts().regular(8)));
		row.add(new Chunk(value, new Font(context.fonts().bold().getBaseFont(), 10, Font.BOLD, TEXT)));
		return row;
	}

	private void addQuietRow(PdfPTable table, RenderContext context, String label, String value, boolean emphasised) {
		Font labelFont = emphasised ? new Font(context.fonts().bold().getBaseFont(), 11, Font.BOLD, TEXT)
				: new Font(context.fonts().regular().getBaseFont(), 9, Font.NORMAL, MUTED);
		Font valueFont = emphasised ? labelFont : new Font(context.fonts().bold().getBaseFont(), 10, Font.BOLD, TEXT);

		table.addCell(quietCell(new Phrase(label, labelFont), Element.ALIGN_LEFT));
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
}
