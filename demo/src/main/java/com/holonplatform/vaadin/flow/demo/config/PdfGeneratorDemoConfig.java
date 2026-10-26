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
package com.holonplatform.vaadin.flow.demo.config;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;
import com.holonplatform.vaadin.flow.pdf.generator.layout.Documents;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;

/**
 * Wires the {@code holon-vaadin-flow-pdf-generator} module into the demo application.
 *
 * <p>
 * The module itself carries no Spring dependency, so the beans are declared here. Because the four
 * bundled layouts render any {@link PdfDocument}, one registry and one generator serve every
 * domain the module ships — invoices, receipts, statements, vouchers, dunning letters and the
 * accounting reports alike.
 *
 * <p>
 * Collecting every {@code PdfTemplate<PdfDocument>} bean means an application can contribute its
 * own layout simply by publishing one; when it publishes none, the four bundled layouts are used.
 *
 * <p>
 * The sample tenants below are demo data, not library defaults.
 */
@Configuration
public class PdfGeneratorDemoConfig {

	/**
	 * Builds the registry from every layout bean in the context, falling back to the four bundled
	 * layouts when the application contributes none.
	 * @param templates the discovered layouts, never <code>null</code>
	 * @return the template registry
	 */
	@Bean
	public TemplateRegistry<PdfDocument> documentTemplateRegistry(ObjectProvider<PdfTemplate<PdfDocument>> templates) {
		List<PdfTemplate<PdfDocument>> contributed = templates.stream().toList();
		return contributed.isEmpty() ? Documents.templates() : TemplateRegistry.of(contributed);
	}

	/**
	 * The document PDF generator, pre-wired with QR code support and per-document currency
	 * formatting.
	 * @param registry the template registry, not <code>null</code>
	 * @param themes the tenant theme service, not <code>null</code>
	 * @return the generator
	 */
	@Bean
	public PdfGenerator<PdfDocument> documentPdfGenerator(TemplateRegistry<PdfDocument> registry,
			TenantThemeService themes) {
		return Documents.generator(registry, themes);
	}

	/**
	 * An in-memory theme service seeded with the demo tenants. A real application would back this
	 * with its own tenant store.
	 * @return the seeded theme service
	 */
	@Bean
	public TenantThemeService tenantThemeService() {
		TenantThemeService service = TenantThemeService.inMemory();

		service.save(TenantTheme.builder("acme").displayName("ACME Logistics, Inc.")
				.tagline("Freight forwarding & customs brokerage").brandColors("#141B41", "#F58220")
				.textColor("#141B41").build(), "bold", "bold", "modern", "classic");

		service.save(TenantTheme.builder("lumen").displayName("Lumen Studio").tagline("Design & brand systems")
				.brandColors("#18181B", "#6366F1").textColor("#18181B").build(), "minimal", "minimal", "modern");

		service.save(TenantTheme.defaultTheme());

		return service;
	}
}
