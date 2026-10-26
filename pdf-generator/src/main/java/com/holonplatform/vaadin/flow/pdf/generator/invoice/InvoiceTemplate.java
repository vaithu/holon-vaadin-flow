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

import org.openpdf.text.Document;

import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

/**
 * Renders an invoice in one specific visual style.
 *
 * <p>
 * Each implementation owns a complete layout — header, line items, totals and closing notes — so
 * that switching templates produces a visually distinct document from identical billing data.
 * Shared concerns such as typography and currency formatting are supplied through the
 * {@link RenderContext}.
 *
 * <p>
 * To add a layout: implement this interface, pick a unique {@link #id()}, ship a preview asset on
 * the classpath, and register the template with a
 * {@link com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry}.
 *
 * @since 12.0.1
 */
public interface InvoiceTemplate {

	/**
	 * Gets the stable identifier used for persistence and template selection.
	 * @return the template id, never <code>null</code> or blank
	 */
	String id();

	/**
	 * Gets the human-readable name shown in a template picker.
	 * @return the display name, never <code>null</code>
	 */
	String displayName();

	/**
	 * Gets a one-line description of the layout's personality.
	 * @return the description, never <code>null</code>
	 */
	String description();

	/**
	 * Gets the absolute classpath location of a preview image (SVG or PNG) for a template gallery.
	 * @return the preview asset location, never <code>null</code>
	 */
	String previewAsset();

	/**
	 * Renders the document body.
	 * <p>
	 * The {@link Document} is already open on entry and is closed by the caller, so
	 * implementations must not open or close it themselves.
	 * @param document the open target document, not <code>null</code>
	 * @param invoice the invoice to render, not <code>null</code>
	 * @param theme the tenant theme to apply, not <code>null</code>
	 * @param context the render context, not <code>null</code>
	 * @throws Exception if rendering fails; the caller wraps this in a
	 *         {@link com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException}
	 */
	void render(Document document, Invoice invoice, TenantTheme theme, RenderContext context) throws Exception;
}
