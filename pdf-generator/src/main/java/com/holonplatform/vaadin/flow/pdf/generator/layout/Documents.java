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

import java.util.List;

import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;
import com.holonplatform.vaadin.flow.pdf.generator.layout.internal.BoldBandLayout;
import com.holonplatform.vaadin.flow.pdf.generator.layout.internal.ClassicCenteredLayout;
import com.holonplatform.vaadin.flow.pdf.generator.layout.internal.MinimalMonoLayout;
import com.holonplatform.vaadin.flow.pdf.generator.layout.internal.ModernAccentLayout;

/**
 * Zero-configuration entry point for every {@link PdfDocument}.
 *
 * <p>
 * The four bundled visual styles are domain-neutral, so one generator renders an invoice, a
 * receipt, a statement, a voucher, a dunning letter or a trial balance alike:
 *
 * <pre>
 * byte[] invoice = Documents.generator().generate(someInvoice);
 * byte[] receipt = Documents.generator().generate(someReceipt, theme, "bold");
 * </pre>
 *
 * <p>
 * Supply a {@link TenantThemeService} to resolve branding by tenant id:
 *
 * <pre>
 * PdfGenerator&lt;Receipt&gt; generator = Documents.generator(themeService);
 * byte[] pdf = generator.generateFor("acme", receipt);
 * </pre>
 *
 * @since 12.0.1
 */
public final class Documents {

	/** Id of the style rendered when no template is requested. */
	public static final String DEFAULT_TEMPLATE_ID = ModernAccentLayout.TEMPLATE_ID;

	private Documents() {
	}

	/**
	 * Gets the four styles bundled with this module: {@code modern}, {@code classic}, {@code bold}
	 * and {@code minimal}.
	 * @param <T> the document model type
	 * @return a new template registry, never <code>null</code>
	 */
	public static <T extends PdfDocument> TemplateRegistry<T> templates() {
		return TemplateRegistry.of(Documents.<T>layouts());
	}

	/**
	 * Gets the four bundled styles as a list, for an application that registers them as beans or
	 * mixes them with its own.
	 * @param <T> the document model type
	 * @return a new list of layouts, never <code>null</code>
	 */
	public static <T extends PdfDocument> List<PdfTemplate<T>> layouts() {
		return List.of(new ModernAccentLayout<T>(), new ClassicCenteredLayout<T>(), new BoldBandLayout<T>(),
				new MinimalMonoLayout<T>());
	}

	/**
	 * Creates a generator using the built-in styles.
	 * @param <T> the document model type
	 * @return a new generator, never <code>null</code>
	 */
	public static <T extends PdfDocument> PdfGenerator<T> generator() {
		return generator(Documents.<T>templates(), null);
	}

	/**
	 * Creates a generator using the built-in styles and the given tenant branding store, enabling
	 * {@link PdfGenerator#generateFor(String, Object)}.
	 * @param <T> the document model type
	 * @param themes the tenant theme service, not <code>null</code>
	 * @return a new generator, never <code>null</code>
	 */
	public static <T extends PdfDocument> PdfGenerator<T> generator(TenantThemeService themes) {
		return generator(Documents.<T>templates(), themes);
	}

	/**
	 * Creates a generator from an existing registry, for an application that contributes its own
	 * styles.
	 * @param <T> the document model type
	 * @param templates the template registry, not <code>null</code>
	 * @param themes the tenant theme service, may be <code>null</code>
	 * @return a new generator, never <code>null</code>
	 */
	public static <T extends PdfDocument> PdfGenerator<T> generator(TemplateRegistry<T> templates,
			TenantThemeService themes) {
		PdfGenerator.Builder<T> builder = PdfGenerator.<T>builder().registry(templates)
				.currency(PdfDocument::currencyCode);
		if (themes != null) {
			builder.themes(themes);
		}
		return builder.build();
	}
}
