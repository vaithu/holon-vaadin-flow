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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class TenantTemplatePreferenceTest {

	@Test
	void empty_allow_list_permits_every_template() {
		TenantTemplatePreference pref = new TenantTemplatePreference("acme", List.of(), "modern");
		assertThat(pref.allows("anything")).isTrue();
		assertThat(pref.allows("still-ok")).isTrue();
	}

	@Test
	void explicit_list_only_permits_listed_templates() {
		TenantTemplatePreference pref = new TenantTemplatePreference("acme", List.of("modern", "bold"), "modern");
		assertThat(pref.allows("modern")).isTrue();
		assertThat(pref.allows("bold")).isTrue();
		assertThat(pref.allows("minimal")).isFalse();
		assertThat(pref.allows("classic")).isFalse();
	}

	@Test
	void tenant_id_must_be_nonblank() {
		assertThatThrownBy(() -> new TenantTemplatePreference(null, List.of(), "modern"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new TenantTemplatePreference("   ", List.of(), "modern"))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void null_list_is_normalized_to_empty() {
		TenantTemplatePreference pref = new TenantTemplatePreference("acme", null, "modern");
		assertThat(pref.allowedTemplates()).isEmpty();
		assertThat(pref.allows("anything")).isTrue();
	}

	@Test
	void unrestricted_factory_allows_everything() {
		TenantTemplatePreference pref = TenantTemplatePreference.unrestricted("acme");
		assertThat(pref.allowedTemplates()).isEmpty();
		assertThat(pref.defaultTemplateId()).isNull();
		assertThat(pref.allows("whatever")).isTrue();
	}

	@Test
	void allow_list_is_defensively_copied() {
		List<String> ids = new ArrayList<>(List.of("modern"));
		TenantTemplatePreference pref = new TenantTemplatePreference("acme", ids, "modern");
		ids.add("bold");
		assertThat(pref.allowedTemplates()).containsExactly("modern");
		assertThat(pref.allows("bold")).isFalse();
	}
}
