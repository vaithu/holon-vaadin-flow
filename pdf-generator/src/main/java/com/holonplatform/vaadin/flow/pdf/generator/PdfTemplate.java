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
package com.holonplatform.vaadin.flow.pdf.generator;

import org.openpdf.text.Document;

import com.holonplatform.vaadin.flow.pdf.generator.internal.TemplatePreviews;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * Renders a document model in one specific visual style.
 *
 * <p>
 * A template contributes content only: the {@link PdfGenerator} owns the whole OpenPDF lifecycle
 * — writer, document open and close, font loading, page margins and the page footer — and hands
 * everything a layout needs through the {@link RenderContext}.
 *
 * <p>
 * To add a layout: implement this interface, pick a unique {@link #id()}, ship a preview asset on
 * the classpath, and register the template with a {@link TemplateRegistry}.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public interface PdfTemplate<T> {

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
	 * Gets the preview image for a template gallery, recoloured to match the given theme.
	 *
	 * <p>
	 * A packaged SVG preview that declares the {@code .accent-bg}, {@code .accent-stroke},
	 * {@code .accent-fg}, {@code .ink} and {@code .muted} style rules is re-tinted with the
	 * theme's brand colours, so a picker shows what the tenant will actually get rather than the
	 * palette the asset happened to be drawn with. Assets that declare none of those rules — and
	 * layouts that ignore the theme palette altogether, such as a monochrome design — are returned
	 * untouched.
	 * @param theme the theme to preview under, or <code>null</code> for the asset's own palette
	 * @return the preview image bytes, never <code>null</code>; an empty SVG when the asset cannot
	 *         be read
	 */
	default byte[] preview(TenantTheme theme) {
		return TemplatePreviews.render(previewAsset(), theme);
	}

	/**
	 * Renders the document body.
	 * <p>
	 * The {@link Document} is already open on entry and is closed by the caller, so
	 * implementations must not open or close it themselves.
	 * @param document the open target document, not <code>null</code>
	 * @param context the render context, carrying the model, the theme, the fonts, the money
	 *        formatter and the barcode service, not <code>null</code>
	 * @throws Exception if rendering fails; the caller wraps this in a
	 *         {@link PdfGenerationException}
	 */
	void render(Document document, RenderContext<T> context) throws Exception;
}
