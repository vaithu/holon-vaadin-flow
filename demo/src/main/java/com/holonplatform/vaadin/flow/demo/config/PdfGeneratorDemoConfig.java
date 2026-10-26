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

import java.awt.Color;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.InvoicePdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTemplatePreference;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

/**
 * Wires the {@code holon-vaadin-flow-pdf-generator} module into the demo application.
 *
 * <p>
 * The module itself carries no Spring dependency, so the beans are declared here. Collecting every
 * {@link InvoiceTemplate} bean means an application can contribute its own layout simply by
 * publishing one.
 *
 * <p>
 * The sample tenants below are demo data, not library defaults.
 */
@Configuration
public class PdfGeneratorDemoConfig {

	/**
	 * Builds the registry from every {@link InvoiceTemplate} bean in the context, falling back to
	 * the four bundled layouts when the application contributes none.
	 * @param templates the discovered templates, never <code>null</code>
	 * @return the template registry
	 */
	@Bean
	public TemplateRegistry invoiceTemplateRegistry(List<InvoiceTemplate> templates) {
		return templates.isEmpty() ? TemplateRegistry.ofDefaults() : TemplateRegistry.of(templates);
	}

	/**
	 * The shared ZXing-backed barcode service used to embed payment QR codes.
	 * @return the barcode service
	 */
	@Bean
	public BarcodeService barcodeService() {
		return BarcodeService.get();
	}

	/**
	 * The PDF generator.
	 * @param registry the template registry, not <code>null</code>
	 * @param barcodes the barcode service, not <code>null</code>
	 * @return the generator
	 */
	@Bean
	public InvoicePdfGenerator invoicePdfGenerator(TemplateRegistry registry, BarcodeService barcodes) {
		return InvoicePdfGenerator.builder().registry(registry).barcodes(barcodes).build();
	}

	/**
	 * An in-memory theme service seeded with the demo tenants. A real application would back this
	 * with its own tenant store.
	 * @param registry the template registry, not <code>null</code>
	 * @return the seeded theme service
	 */
	@Bean
	public TenantThemeService tenantThemeService(TemplateRegistry registry) {
		TenantThemeService service = TenantThemeService.inMemory(registry);

		service.save(TenantTheme.builder("acme").displayName("ACME Logistics, Inc.")
				.tagline("Freight forwarding & customs brokerage").primaryColor(new Color(20, 27, 65))
				.accentColor(new Color(245, 130, 32)).textColor(new Color(20, 27, 65)).build());
		service.saveTemplatePreference(
				new TenantTemplatePreference("acme", List.of("bold", "modern", "classic"), "bold"));

		service.save(TenantTheme.builder("lumen").displayName("Lumen Studio").tagline("Design & brand systems")
				.primaryColor(new Color(24, 24, 27)).accentColor(new Color(99, 102, 241))
				.textColor(new Color(24, 24, 27)).build());
		service.saveTemplatePreference(
				new TenantTemplatePreference("lumen", List.of("minimal", "modern"), "minimal"));

		service.save(TenantTheme.builder("default").displayName("My Company").tagline("").build());

		return service;
	}
}
