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

import org.openpdf.text.Document;

import com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * Base for the bundled visual styles: asks the model to describe itself, then draws the resulting
 * {@link DocumentView}.
 *
 * <p>
 * Because the description is domain-neutral, one of these renders an invoice, a receipt, a
 * statement or a trial balance equally well.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
abstract class AbstractDocumentLayout<T extends PdfDocument> implements PdfTemplate<T> {

	@Override
	public final void render(Document document, RenderContext<T> context) throws Exception {
		DocumentView view = context.model().describe(DocumentContext.from(context));
		if (view == null) {
			throw new IllegalStateException(
					context.model().getClass().getName() + ".describe(...) returned null");
		}
		renderView(document, view, context);
	}

	/**
	 * Draws the described document in this style.
	 * @param document the open target document, not <code>null</code>
	 * @param view the described document, not <code>null</code>
	 * @param context the render context, not <code>null</code>
	 * @throws Exception if rendering fails
	 */
	protected abstract void renderView(Document document, DocumentView view, RenderContext<T> context) throws Exception;
}
