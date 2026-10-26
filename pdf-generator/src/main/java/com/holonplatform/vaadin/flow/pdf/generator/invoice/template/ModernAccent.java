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
import org.openpdf.text.Image;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.draw.LineSeparator;

import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

/**
 * The default layout: logo on the left and company details on the right, an accent rule under the
 * header, a tinted line-items table and a right-aligned totals panel.
 *
 * @since 12.0.1
 */
public class ModernAccent implements InvoiceTemplate {

	/** The id this template registers under. */
	public static final String TEMPLATE_ID = "modern";

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
	private static final Color ALTERNATE_ROW = new Color(248, 249, 250);
	private static final Color BORDER = new Color(225, 228, 232);

	@Override
	public String id() {
		return TEMPLATE_ID;
	}

	@Override
	public String displayName() {
		return "Modern";
	}

	@Override
	public String description() {
		return "Logo and company header, accent rule, classic line-items table.";
	}

	@Override
	public String previewAsset() {
		return "/META-INF/holon/pdf-generator/templates/modern-preview.svg";
	}

	@Override
	public void render(Document document, Invoice invoice, TenantTheme theme, RenderContext context) throws Exception {
		Color accent = ThemePalette.asBase(theme.accentColor());
		Color text = ThemePalette.asBase(theme.textColor());
		Color muted = ThemePalette.asBase(theme.mutedColor());

		renderHeader(document, theme, context);

		LineSeparator rule = new LineSeparator();
		rule.setLineColor(accent);
		rule.setLineWidth(1.5f);
		document.add(rule);
		document.add(PdfPrimitives.spacer(6));

		renderTitleAndDates(document, invoice, context, text, muted);
		renderBillTo(document, invoice, context);
		renderItems(document, invoice, context, accent, text);
		renderTotals(document, invoice, context, accent, text);

		PaymentQr.resolve(context).ifPresent(qr -> {
			PdfPTable panel = QrPrimitives.captionedQrPanel(qr, context.fonts(), accent, true);
			panel.setHorizontalAlignment(Element.ALIGN_RIGHT);
			document.add(panel);
		});

		if (invoice.isQuotation()) {
			document.add(PdfPrimitives.spacer(14));
			document.add(new Paragraph("This quotation is valid for 30 days from the issue date.",
					context.fonts().italic(9)));
		}
	}

	private void renderHeader(Document document, TenantTheme theme, RenderContext context) throws Exception {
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

	private void renderTitleAndDates(Document document, Invoice invoice, RenderContext context, Color text,
			Color muted) {
		PdfPTable meta = new PdfPTable(new float[] { 2.4f, 1f, 1f });
		meta.setWidthPercentage(100);
		meta.setSpacingAfter(14f);
		meta.addCell(PdfPrimitives.metaValue(invoice.title() + "  " + invoice.number(), context.fonts().bold(22),
				text));
		meta.addCell(PdfPrimitives.metaLabel("Issue date", context.fonts().regular(8), muted));
		meta.addCell(PdfPrimitives.metaLabel(invoice.isQuotation() ? "Valid until" : "Due date",
				context.fonts().regular(8), muted));
		meta.addCell(PdfPrimitives.metaValue("", context.fonts().regular(8), text));
		meta.addCell(PdfPrimitives.metaValue(invoice.issueDate().format(DATE), context.fonts().regular(11), text));
		meta.addCell(PdfPrimitives.metaValue(invoice.dueDate() == null ? "â€”" : invoice.dueDate().format(DATE),
				context.fonts().regular(11), text));
		document.add(meta);
	}

	private void renderBillTo(Document document, Invoice invoice, RenderContext context) {
		Paragraph billTitle = new Paragraph("BILL TO", context.fonts().bold(8));
		billTitle.setSpacingAfter(2);
		document.add(billTitle);
		document.add(new Paragraph(invoice.customerName(), context.fonts().bold(11)));
		for (String line : invoice.customerAddress()) {
			Paragraph paragraph = new Paragraph(line, context.fonts().regular(10));
			paragraph.setSpacingAfter(0);
			document.add(paragraph);
		}
		document.add(PdfPrimitives.spacer(14));
	}

	private void renderItems(Document document, Invoice invoice, RenderContext context, Color accent, Color text) {
		PdfPTable items = new PdfPTable(new float[] { 5f, 1f, 1.6f, 1.6f });
		items.setWidthPercentage(100);
		items.setSpacingAfter(0);
		PdfPrimitives.tintedHeader(items, accent, new String[] { "Description", "Qty", "Unit price", "Amount" },
				new int[] { Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT });

		boolean alternate = false;
		for (Invoice.LineItem item : invoice.items()) {
			PdfPrimitives.bodyRow(items, context.fonts(), text, BORDER, alternate ? ALTERNATE_ROW : Color.WHITE,
					item.description(), String.valueOf(item.quantity()), context.currency().format(item.unitPrice()),
					context.currency().format(item.lineTotal()), alternate);
			alternate = !alternate;
		}
		document.add(items);
		document.add(PdfPrimitives.spacer(6));
	}

	private void renderTotals(Document document, Invoice invoice, RenderContext context, Color accent, Color text) {
		PdfPTable totals = new PdfPTable(new float[] { 1.4f, 1f });
		totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
		totals.setWidthPercentage(45);
		totals.setSpacingBefore(4);
		PdfPrimitives.totalRow(totals, context.fonts(), "Subtotal", context.currency().format(invoice.subtotal()),
				Color.WHITE, text, false, BORDER);
		PdfPrimitives.totalRow(totals, context.fonts(), context.formatTaxLabel(),
				context.currency().format(invoice.taxAmount()), ALTERNATE_ROW, text, false, BORDER);
		PdfPrimitives.totalRow(totals, context.fonts(), "TOTAL", context.currency().format(invoice.total()), accent,
				ThemePalette.contrastingText(accent), true, BORDER);
		document.add(totals);
	}
}
