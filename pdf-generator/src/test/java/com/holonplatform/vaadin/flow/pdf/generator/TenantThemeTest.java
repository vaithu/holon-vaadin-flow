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

import java.awt.Color;
import java.io.ByteArrayInputStream;

import org.junit.jupiter.api.Test;

class TenantThemeTest {

	private static final byte[] PNG_HEAD = { (byte) 0x89, 0x50, 0x4E, 0x47 };

	@Test
	void default_theme_has_no_logo_and_basic_colors() {
		TenantTheme theme = TenantTheme.defaultTheme("t1");
		assertThat(theme.tenantId()).isEqualTo("t1");
		assertThat(theme.displayName()).isEqualTo("My Company");
		assertThat(theme.hasLogo()).isFalse();
		assertThat(theme.primaryColor()).isInstanceOf(Color.class);
		assertThat(theme.fonts()).isEqualTo(TenantTheme.FontPair.DEFAULT);
	}

	@Test
	void builder_sets_all_fields() {
		TenantTheme theme = TenantTheme.builder("acme").displayName("ACME").tagline("Freight")
				.primaryColor(new Color(20, 27, 65)).accentColor(new Color(245, 130, 32)).build();

		assertThat(theme.tenantId()).isEqualTo("acme");
		assertThat(theme.displayName()).isEqualTo("ACME");
		assertThat(theme.tagline()).isEqualTo("Freight");
		assertThat(theme.primaryColor().getRed()).isEqualTo(20);
		assertThat(theme.accentColor().getGreen()).isEqualTo(130);
	}

	@Test
	void logo_bytes_make_hasLogo_true() {
		TenantTheme theme = TenantTheme.builder("logo-test")
				.logoFromStream(new ByteArrayInputStream(PNG_HEAD), "image/png").build();
		assertThat(theme.hasLogo()).isTrue();
		assertThat(theme.logoMime()).isEqualTo("image/png");
		assertThat(theme.logoBytes()).hasSize(4);
	}

	@Test
	void hasLogo_returns_false_when_bytes_are_empty() {
		TenantTheme theme = TenantTheme.builder("empty").logoFromStream(new ByteArrayInputStream(new byte[0]), "x")
				.build();
		assertThat(theme.hasLogo()).isFalse();
	}

	@Test
	void blank_tenant_id_is_rejected() {
		assertThatThrownBy(() -> TenantTheme.builder("  ")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> TenantTheme.defaultTheme(null)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void null_colors_fall_back_to_defaults() {
		TenantTheme theme = new TenantTheme("t", null, null, null, null, null, null, null, null, null);
		assertThat(theme.displayName()).isEmpty();
		assertThat(theme.tagline()).isEmpty();
		assertThat(theme.primaryColor()).isNotNull();
		assertThat(theme.accentColor()).isNotNull();
		assertThat(theme.textColor()).isNotNull();
		assertThat(theme.mutedColor()).isNotNull();
		assertThat(theme.fonts()).isEqualTo(TenantTheme.FontPair.DEFAULT);
	}

	@Test
	void equals_and_hashcode_compare_logo_content_not_identity() {
		TenantTheme a = TenantTheme.builder("x").displayName("X")
				.logoFromStream(new ByteArrayInputStream(PNG_HEAD), "image/png").build();
		TenantTheme b = TenantTheme.builder("x").displayName("X")
				.logoFromStream(new ByteArrayInputStream(PNG_HEAD), "image/png").build();
		TenantTheme c = TenantTheme.builder("x").displayName("Y").build();

		assertThat(a).isEqualTo(b);
		assertThat(a.hashCode()).isEqualTo(b.hashCode());
		assertThat(a).isNotEqualTo(c);
	}

	@Test
	void logo_bytes_are_defensively_copied_on_both_sides() {
		byte[] source = PNG_HEAD.clone();
		TenantTheme theme = new TenantTheme("t", "n", "", null, null, null, null, source, "image/png", null);

		source[0] = 0;
		assertThat(theme.logoBytes()[0]).isEqualTo(PNG_HEAD[0]);

		byte[] exposed = theme.logoBytes();
		exposed[0] = 0;
		assertThat(theme.logoBytes()[0]).isEqualTo(PNG_HEAD[0]);
	}
}
