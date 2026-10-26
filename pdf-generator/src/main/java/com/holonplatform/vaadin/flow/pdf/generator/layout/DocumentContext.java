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

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * Formatting and branding handed to {@link PdfDocument#describe(DocumentContext)}.
 *
 * <p>
 * A document describes itself in already-formatted strings, so the money formatter, the date
 * formatter and the QR encoder all live here rather than being re-derived per document type.
 *
 * @param theme the tenant branding, not <code>null</code>
 * @param currency the money formatter for this document, not <code>null</code>
 * @param barcodes the barcode service, may be <code>null</code> to suppress QR rendering
 *
 * @since 12.0.1
 */
public record DocumentContext(TenantTheme theme, NumberFormat currency, BarcodeService barcodes) {

	/** How dates print unless a document formats them itself. */
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

	public DocumentContext {
		Objects.requireNonNull(theme, "Tenant theme must not be null");
		Objects.requireNonNull(currency, "Currency formatter must not be null");
	}

	/**
	 * Adapts a template render context, so a document and a hand-written template format alike.
	 * @param context the render context, not <code>null</code>
	 * @return the document context, never <code>null</code>
	 */
	public static DocumentContext from(RenderContext<?> context) {
		Objects.requireNonNull(context, "Render context must not be null");
		return new DocumentContext(context.theme(), context.currency(), context.barcodes());
	}

	/**
	 * Formats a monetary amount in the document currency.
	 * @param amount the amount, may be <code>null</code>
	 * @return the formatted amount, or an em dash when the amount is <code>null</code>
	 */
	public String money(BigDecimal amount) {
		return (amount == null) ? "—" : currency.format(amount);
	}

	/**
	 * Formats a date.
	 * @param date the date, may be <code>null</code>
	 * @return the formatted date, or an em dash when the date is <code>null</code>
	 */
	public String date(LocalDate date) {
		return (date == null) ? "—" : date.format(DATE);
	}
}
