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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

import com.holonplatform.vaadin.flow.pdf.generator.internal.DefaultPdfGeneratorBuilder;

/**
 * Renders a document model to PDF using a registered {@link PdfTemplate} and a {@link TenantTheme}.
 *
 * <p>
 * The generator owns every mechanical concern — the OpenPDF writer and document lifecycle, font
 * loading and embedding, page size and margins, the page footer, money formatting, template
 * resolution and error handling — so a caller only supplies a model, and a template only draws.
 *
 * <p>
 * Generation is CPU-bound and synchronous: in a Vaadin UI, run it off the UI thread and push the
 * result back through {@code UI.access(...)}.
 *
 * <p>
 * A domain module normally ships a ready-made generator, so that rendering is a one-liner:
 *
 * <pre>
 * byte[] pdf = InvoicePdf.generator().generate(invoice);
 * </pre>
 *
 * <p>
 * Build one directly to plug in your own model and layouts:
 *
 * <pre>
 * PdfGenerator&lt;PurchaseOrder&gt; generator = PdfGenerator.&lt;PurchaseOrder&gt;builder()
 * 		.registry(TemplateRegistry.of(new CompactOrder(), new DetailedOrder()))
 * 		.currency(PurchaseOrder::currency)
 * 		.themes(themeService)
 * 		.build();
 *
 * byte[] pdf = generator.generateFor("acme", order);
 * </pre>
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public interface PdfGenerator<T> {

	/**
	 * Renders a model to PDF.
	 * @param model the model to render, not <code>null</code>
	 * @param theme the tenant branding to apply; when <code>null</code>, the
	 *        {@link TenantTheme#defaultTheme() default theme} is used
	 * @param templateId the id of the template to use; when <code>null</code> or unknown, the
	 *        registry's {@link TemplateRegistry#fallback() fallback} template is used
	 * @return the rendered document bytes, never <code>null</code> and never empty
	 * @throws PdfGenerationException if the document could not be rendered, or if the registry
	 *         holds no template at all
	 */
	byte[] generate(T model, TenantTheme theme, String templateId);

	/**
	 * Renders a model to PDF using the default theme and the fallback template.
	 * @param model the model to render, not <code>null</code>
	 * @return the rendered document bytes, never <code>null</code> and never empty
	 * @throws PdfGenerationException if the document could not be rendered
	 */
	default byte[] generate(T model) {
		return generate(model, null, null);
	}

	/**
	 * Renders a model to PDF using the default theme and the given template.
	 * @param model the model to render, not <code>null</code>
	 * @param templateId the id of the template to use, may be <code>null</code>
	 * @return the rendered document bytes, never <code>null</code> and never empty
	 * @throws PdfGenerationException if the document could not be rendered
	 */
	default byte[] generate(T model, String templateId) {
		return generate(model, null, templateId);
	}

	/**
	 * Renders a model to PDF using the given theme and the fallback template.
	 * @param model the model to render, not <code>null</code>
	 * @param theme the tenant branding to apply, may be <code>null</code>
	 * @return the rendered document bytes, never <code>null</code> and never empty
	 * @throws PdfGenerationException if the document could not be rendered
	 */
	default byte[] generate(T model, TenantTheme theme) {
		return generate(model, theme, null);
	}

	/**
	 * Renders a model to PDF for the given tenant, resolving both the tenant branding and the
	 * tenant's preferred template through the configured {@link TenantThemeService}.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @param model the model to render, not <code>null</code>
	 * @return the rendered document bytes, never <code>null</code> and never empty
	 * @throws IllegalStateException if no {@link TenantThemeService} was configured through
	 *         {@link Builder#themes(TenantThemeService)}
	 * @throws PdfGenerationException if the document could not be rendered
	 */
	byte[] generateFor(String tenantId, T model);

	/**
	 * Renders a model to PDF and exposes it as a stream, for use with a Vaadin
	 * {@code DownloadHandler}.
	 * @param model the model to render, not <code>null</code>
	 * @param theme the tenant branding to apply, may be <code>null</code>
	 * @param templateId the id of the template to use, may be <code>null</code>
	 * @return a stream over the rendered document, never <code>null</code>
	 * @throws PdfGenerationException if the document could not be rendered
	 */
	default InputStream streamFor(T model, TenantTheme theme, String templateId) {
		return new ByteArrayInputStream(generate(model, theme, templateId));
	}

	/**
	 * Renders a model to PDF and writes it to the given stream, which is not closed.
	 * @param model the model to render, not <code>null</code>
	 * @param theme the tenant branding to apply, may be <code>null</code>
	 * @param templateId the id of the template to use, may be <code>null</code>
	 * @param out the target stream, not <code>null</code>
	 * @throws PdfGenerationException if the document could not be rendered or written
	 */
	default void writeTo(T model, TenantTheme theme, String templateId, OutputStream out) {
		try {
			out.write(generate(model, theme, templateId));
		} catch (IOException e) {
			throw new PdfGenerationException("Failed to write the rendered document to the target stream", e);
		}
	}

	/**
	 * Renders a model to PDF and writes it to the given file, creating or replacing it.
	 * @param model the model to render, not <code>null</code>
	 * @param theme the tenant branding to apply, may be <code>null</code>
	 * @param templateId the id of the template to use, may be <code>null</code>
	 * @param file the target file, not <code>null</code>
	 * @throws PdfGenerationException if the document could not be rendered or written
	 */
	default void writeTo(T model, TenantTheme theme, String templateId, Path file) {
		try {
			Files.write(file, generate(model, theme, templateId));
		} catch (IOException e) {
			throw new PdfGenerationException("Failed to write the rendered document to '" + file + "'", e);
		}
	}

	/**
	 * Gets a builder for a new generator.
	 * @param <T> the document model type
	 * @return a new builder
	 */
	static <T> Builder<T> builder() {
		return new DefaultPdfGeneratorBuilder<>();
	}

	/**
	 * Fluent {@link PdfGenerator} builder.
	 *
	 * @param <T> the document model type
	 *
	 * @since 12.0.1
	 */
	interface Builder<T> {

		/**
		 * Sets the template registry to resolve template ids against. Required.
		 * @param registry the registry, not <code>null</code>
		 * @return this builder
		 */
		Builder<T> registry(TemplateRegistry<T> registry);

		/**
		 * Sets the barcode service used to render payment QR codes. Defaults to
		 * {@link BarcodeService#get()}; pass <code>null</code> to suppress QR rendering entirely.
		 * @param barcodes the barcode service, may be <code>null</code>
		 * @return this builder
		 */
		Builder<T> barcodes(BarcodeService barcodes);

		/**
		 * Sets the tenant theme service backing {@link PdfGenerator#generateFor(String, Object)}.
		 * @param themes the tenant theme service, not <code>null</code>
		 * @return this builder
		 */
		Builder<T> themes(TenantThemeService themes);

		/**
		 * Tells the generator where to read the ISO 4217 currency code from, so that templates get
		 * a ready money formatter. Defaults to the US locale decimal format.
		 * @param currencyCode a function extracting the currency code from a model, not
		 *        <code>null</code>
		 * @return this builder
		 */
		Builder<T> currency(Function<T, String> currencyCode);

		/**
		 * Sets the page margin applied to all four sides, in PDF points.
		 * @param margin the margin in points, must not be negative
		 * @return this builder
		 */
		Builder<T> margin(float margin);

		/**
		 * Builds the generator.
		 * @return a new {@link PdfGenerator}
		 * @throws IllegalStateException if no {@link #registry(TemplateRegistry) registry} was set
		 */
		PdfGenerator<T> build();
	}
}
