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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.pdf.generator.document.BusinessDocument;
import com.holonplatform.vaadin.flow.pdf.generator.layout.Documents;

class TenantThemeServiceTest {

	private TenantThemeService service;

	@BeforeEach
	void setUp() {
		service = TenantThemeService.inMemory();
	}

	@Test
	void forTenant_falls_back_to_the_default_theme_when_unknown() {
		TenantTheme theme = service.forTenant("never-registered");
		assertThat(theme.tenantId()).isEqualTo("never-registered");
		assertThat(theme.displayName()).isEqualTo("My Company");
	}

	@Test
	void save_registers_and_overwrites_a_theme() {
		service.save(TenantTheme.builder("acme").displayName("ACME Logistics, Inc.").build());
		assertThat(service.forTenant("acme").displayName()).isEqualTo("ACME Logistics, Inc.");

		service.save(TenantTheme.builder("acme").displayName("ACME Rebranded").build());
		assertThat(service.forTenant("acme").displayName()).isEqualTo("ACME Rebranded");
	}

	@Test
	void save_with_templates_registers_the_theme_and_its_preference_at_once() {
		service.save(TenantTheme.of("acme", "ACME"), "bold", "bold", "modern");

		assertThat(service.forTenant("acme").displayName()).isEqualTo("ACME");
		TenantTemplatePreference pref = service.templatePreference("acme");
		assertThat(pref.defaultTemplateId()).isEqualTo("bold");
		assertThat(pref.allowedTemplates()).containsExactly("bold", "modern");
	}

	@Test
	void a_registered_preference_drives_template_resolution() {
		service.saveTemplatePreference(new TenantTemplatePreference("acme", List.of("bold", "modern"), "bold"));
		TemplateRegistry<BusinessDocument> registry = Documents.<BusinessDocument>templates();

		assertThat(registry.forPreference(service.templatePreference("acme"))).get().extracting(PdfTemplate::id)
				.isEqualTo("bold");
		assertThat(registry.forPreference(service.templatePreference("new-tenant"))).get()
				.extracting(PdfTemplate::id).isEqualTo("modern");
	}

	@Test
	void template_preferences_limit_what_a_tenant_sees() {
		service.saveTemplatePreference(new TenantTemplatePreference("acme", List.of("modern", "minimal"), "modern"));
		assertThat(Documents.<BusinessDocument>templates().forTenant(service.templatePreference("acme"))).extracting(PdfTemplate::id)
				.containsExactly("modern", "minimal");
	}

	@Test
	void templatePreference_falls_back_to_unrestricted() {
		TenantTemplatePreference pref = service.templatePreference("nobody");
		assertThat(pref.tenantId()).isEqualTo("nobody");
		assertThat(pref.allowedTemplates()).isEmpty();
	}
}
