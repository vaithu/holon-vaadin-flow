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

import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

class TenantThemeServiceTest {

	private TenantThemeService service;

	@BeforeEach
	void setUp() {
		service = TenantThemeService.inMemory(TemplateRegistry.ofDefaults());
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
	void default_template_honours_the_tenant_preference() {
		service.saveTemplatePreference(new TenantTemplatePreference("acme", List.of("bold", "modern"), "bold"));
		assertThat(service.defaultTemplateFor("acme")).map(InvoiceTemplate::id).contains("bold");
	}

	@Test
	void unknown_tenant_default_picks_the_first_registered_template() {
		assertThat(service.defaultTemplateFor("new-tenant")).map(InvoiceTemplate::id).contains("modern");
	}

	@Test
	void default_template_is_empty_when_no_template_is_registered() {
		TenantThemeService empty = TenantThemeService.inMemory(TemplateRegistry.of(List.of()));
		assertThat(empty.defaultTemplateFor("anyone")).isEmpty();
	}

	@Test
	void template_preferences_limit_what_a_tenant_sees() {
		service.saveTemplatePreference(new TenantTemplatePreference("acme", List.of("modern", "minimal"), "modern"));
		assertThat(service.templatesFor("acme")).extracting(InvoiceTemplate::id).containsExactly("modern", "minimal");
	}

	@Test
	void template_preferences_default_returns_all_when_no_pref() {
		assertThat(service.templatesFor("unknown-tenant")).extracting(InvoiceTemplate::id)
				.containsExactlyInAnyOrder("modern", "classic", "bold", "minimal");
	}

	@Test
	void templatePreference_falls_back_to_unrestricted() {
		TenantTemplatePreference pref = service.templatePreference("nobody");
		assertThat(pref.tenantId()).isEqualTo("nobody");
		assertThat(pref.allowedTemplates()).isEmpty();
	}
}
