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

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.pdf.draw.LineSeparator;

import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;
import com.holonplatform.vaadin.flow.pdf.generator.template.PdfPrimitives;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;
import com.holonplatform.vaadin.flow.pdf.generator.template.ThemePalette;

/**
 * The default style: logo on the left and company details on the right, an accent rule under the
 * header, a tinted table and a right-aligned totals panel.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public class ModernAccentLayout<T extends PdfDocument> extends AbstractDocumentLayout<T> {

	/** The id this style registers under. */
	public static final String TEMPLATE_ID = "modern";

	private static final Color STRIPE = new Color(248, 249, 250);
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
	protected void renderView(Document document, DocumentView view, RenderContext<T> context) throws Exception {
		Color accent = ThemePalette.asBase(context.theme().accentColor());
		Color text = ThemePalette.asBase(context.theme().textColor());
		Color muted = ThemePalette.asBase(context.theme().mutedColor());

		LayoutParts.masthead(document, context);

		LineSeparator rule = new LineSeparator();
		rule.setLineColor(accent);
		rule.setLineWidth(1.5f);
		document.add(rule);
		document.add(PdfPrimitives.spacer(6));

		document.add(LayoutParts.metaStrip(view, context, text, muted, context.fonts().bold(22)));
		LayoutParts.parties(document, view.parties(), context);

		if (view.table() != null) {
			LayoutParts.filledTable(document, view.table(), context, accent, text, BORDER, STRIPE);
		}
		LayoutParts.totals(document, view.totals(), context, accent, ThemePalette.contrastingText(accent), text, STRIPE,
				BORDER, 45f, Element.ALIGN_RIGHT);

		LayoutParts.qr(document, view, context, accent, Element.ALIGN_RIGHT, true);
		LayoutParts.notes(document, view.notes(), context, context.fonts().italic(9), Element.ALIGN_LEFT);
	}
}
