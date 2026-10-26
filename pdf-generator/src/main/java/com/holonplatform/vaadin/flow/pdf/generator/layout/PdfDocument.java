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

/**
 * A document that can describe itself as a {@link DocumentView}, and is therefore renderable in
 * every bundled visual style without writing a layout.
 *
 * <p>
 * This is the easy way to add a document type. Implement {@link #describe(DocumentContext)}, and
 * {@link Documents#generator()} will render it as Modern, Bold, Classic or Minimal, with tenant
 * branding, fonts, the footer and the payment QR all handled by the core:
 *
 * <pre>
 * public record PackingSlip(String number, String customer, List&lt;String&gt; lines) implements PdfDocument {
 *
 *     &#64;Override
 *     public DocumentView describe(DocumentContext ctx) {
 *         return DocumentView.titled("PACKING SLIP").reference(number)
 *                 .meta("Packed", ctx.date(LocalDate.now()))
 *                 .party("SHIP TO", customer, List.of())
 *                 .table(List.of(DocumentView.Column.text("Item", 5f)),
 *                         lines.stream().map(DocumentView.Row::of).toList())
 *                 .build();
 *     }
 * }
 *
 * byte[] pdf = Documents.&lt;PackingSlip&gt;generator().generate(slip);
 * </pre>
 *
 * <p>
 * Implement {@link com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate} instead when a document
 * needs a layout the spine cannot express.
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface PdfDocument {

	/**
	 * Describes this document as a structured view, ready to be rendered in any visual style.
	 * @param context formatting and branding for this render, not <code>null</code>
	 * @return the document view, never <code>null</code>
	 */
	DocumentView describe(DocumentContext context);

	/**
	 * Gets the ISO 4217 currency code this document is denominated in, driving the money formatter
	 * handed back through {@link DocumentContext#money(java.math.BigDecimal)}.
	 * @return the currency code, or <code>null</code> to use the platform default
	 */
	default String currencyCode() {
		return null;
	}
}
