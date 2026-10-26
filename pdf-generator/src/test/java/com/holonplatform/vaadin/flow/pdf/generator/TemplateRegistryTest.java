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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.pdf.generator.template.FixtureTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

class TemplateRegistryTest {

	@Test
	void registers_all_templates_under_unique_ids() {
		assertThat(newRegistry().all()).extracting(InvoiceTemplate::id).containsExactly("modern", "classic", "bold",
				"minimal");
	}

	@Test
	void resolve_returns_optional_of_known_template() {
		TemplateRegistry registry = newRegistry();
		assertThat(registry.resolve("modern")).isPresent();
		assertThat(registry.resolve("modern").get().displayName()).isEqualTo("modern");
	}

	@Test
	void resolve_returns_empty_for_unknown_id_and_null() {
		TemplateRegistry registry = newRegistry();
		assertThat(registry.resolve("nope")).isEmpty();
		assertThat(registry.resolve(null)).isEmpty();
	}

	@Test
	void forTenant_filters_by_allow_list_and_preserves_its_order() {
		TenantTemplatePreference pref = new TenantTemplatePreference("acme", List.of("bold", "modern"), "bold");
		assertThat(newRegistry().forTenant(pref)).extracting(InvoiceTemplate::id).containsExactly("bold", "modern");
	}

	@Test
	void forTenant_falls_back_to_all_when_no_preference() {
		TemplateRegistry registry = newRegistry();
		assertThat(registry.forTenant(null)).hasSize(4);
		assertThat(registry.forTenant(new TenantTemplatePreference("x", List.of(), "modern"))).hasSize(4);
	}

	@Test
	void forTenant_falls_back_to_all_when_the_allow_list_resolves_to_nothing() {
		TenantTemplatePreference pref = new TenantTemplatePreference("x", List.of("no-such-template"), null);
		assertThat(newRegistry().forTenant(pref)).hasSize(4);
	}

	@Test
	void duplicate_template_ids_fail_fast_on_register() {
		List<InvoiceTemplate> duplicates = List.of(new FixtureTemplate("dup"), new FixtureTemplate("dup"));
		assertThatThrownBy(() -> TemplateRegistry.of(duplicates)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Duplicate template id 'dup'");
	}

	@Test
	void blank_template_ids_fail_fast_on_register() {
		assertThatThrownBy(() -> TemplateRegistry.of(new FixtureTemplate("  ")))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("blank id");
	}

	@Test
	void ofDefaults_registers_the_four_bundled_layouts() {
		assertThat(TemplateRegistry.ofDefaults().all()).extracting(InvoiceTemplate::id).containsExactly("modern",
				"classic", "bold", "minimal");
		assertThat(TemplateRegistry.FALLBACK_TEMPLATE_ID).isEqualTo("modern");
	}

	@Test
	void registry_is_immutable() {
		assertThatThrownBy(() -> newRegistry().all().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

	private static TemplateRegistry newRegistry() {
		return TemplateRegistry.of(new FixtureTemplate("modern"), new FixtureTemplate("classic"),
				new FixtureTemplate("bold"), new FixtureTemplate("minimal"));
	}
}
