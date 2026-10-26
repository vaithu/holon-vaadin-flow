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
import java.io.InputStream;

import com.holonplatform.vaadin.flow.pdf.generator.internal.DefaultInvoicePdfGeneratorBuilder;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

/**
 * Renders an {@link Invoice} to a PDF document using a registered {@link InvoiceTemplate} and a
 * {@link TenantTheme}.
 *
 * <p>
 * Generation is CPU-bound and synchronous: in a Vaadin UI, run it off the UI thread and push the
 * result back through {@code UI.access(...)}.
 *
 * <p>
 * Obtain an instance through {@link #builder()}:
 *
 * <pre>
 * InvoicePdfGenerator generator = InvoicePdfGenerator.builder()
 * 		.registry(TemplateRegistry.ofDefaults())
 * 		.build();
 *
 * byte[] pdf = generator.generate(invoice, theme, "bold");
 * </pre>
 *
 * @since 12.0.1
 */
public interface InvoicePdfGenerator {

	/**
	 * Renders an invoice to PDF.
	 * @param invoice the invoice to render, not <code>null</code>
	 * @param theme the tenant theme to apply, not <code>null</code>
	 * @param templateId the id of the template to use; when <code>null</code> or unknown, the
	 *        registry's {@link TemplateRegistry#FALLBACK_TEMPLATE_ID} is used
	 * @return the rendered document bytes, never <code>null</code> and never empty
	 * @throws PdfGenerationException if the document could not be rendered, or if neither the
	 *         requested nor the fallback template is registered
	 */
	byte[] generate(Invoice invoice, TenantTheme theme, String templateId);

	/**
	 * Renders an invoice to PDF and exposes it as a stream, for use with a Vaadin
	 * {@code DownloadHandler}.
	 * @param invoice the invoice to render, not <code>null</code>
	 * @param theme the tenant theme to apply, not <code>null</code>
	 * @param templateId the id of the template to use, may be <code>null</code>
	 * @return a stream over the rendered document, never <code>null</code>
	 * @throws PdfGenerationException if the document could not be rendered
	 */
	default InputStream streamFor(Invoice invoice, TenantTheme theme, String templateId) {
		return new ByteArrayInputStream(generate(invoice, theme, templateId));
	}

	/**
	 * Gets a builder for a new generator.
	 * @return a new builder
	 */
	static Builder builder() {
		return new DefaultInvoicePdfGeneratorBuilder();
	}

	/**
	 * Fluent builder for {@link InvoicePdfGenerator} instances.
	 *
	 * @since 12.0.1
	 */
	interface Builder {

		/**
		 * Sets the template registry to resolve template ids against. Defaults to
		 * {@link TemplateRegistry#ofDefaults()}.
		 * @param registry the registry, not <code>null</code>
		 * @return this builder
		 */
		Builder registry(TemplateRegistry registry);

		/**
		 * Sets the barcode service used to render payment QR codes. Defaults to
		 * {@link BarcodeService#get()}; pass <code>null</code> to suppress QR rendering entirely.
		 * @param barcodes the barcode service, may be <code>null</code>
		 * @return this builder
		 */
		Builder barcodes(BarcodeService barcodes);

		/**
		 * Sets the page margin applied to all four sides, in PDF points.
		 * @param margin the margin in points, must not be negative
		 * @return this builder
		 */
		Builder margin(float margin);

		/**
		 * Builds the generator.
		 * @return a new {@link InvoicePdfGenerator}
		 */
		InvoicePdfGenerator build();
	}
}
