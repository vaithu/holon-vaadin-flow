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
package com.holonplatform.vaadin.flow.pdf.generator.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.text.NumberFormat;

import org.junit.jupiter.api.Test;
import org.openpdf.text.Font;

import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

class RenderContextTest {

	@Test
	void formatter_returns_US_locale_currency_for_known_codes() {
		assertThat(RenderContext.formatter("USD").format(1234.5)).isEqualTo("$1,234.50");
	}

	@Test
	void formatter_falls_back_to_number_format_for_unknown_codes() {
		NumberFormat nf = RenderContext.formatter("ZZZ");
		assertThat(nf.format(1234.5)).matches("[\\d,]+(\\.\\d+)?");
		assertThat(nf.format(1234.5)).doesNotContain("$");
	}

	@Test
	void formatter_falls_back_for_null_and_blank_codes() {
		assertThat(RenderContext.formatter(null).format(1234.5)).doesNotContain("$");
		assertThat(RenderContext.formatter("  ").format(1234.5)).doesNotContain("$");
	}

	@Test
	void money_formats_with_the_documents_currency() {
		RenderContext<String> context = new RenderContext<>("model", TenantTheme.defaultTheme(), fonts(),
				RenderContext.formatter("USD"), null);
		assertThat(context.money(new BigDecimal("1234.5"))).isEqualTo("$1,234.50");
	}

	@Test
	void the_model_the_theme_the_fonts_and_the_formatter_are_mandatory() {
		assertThatThrownBy(
				() -> new RenderContext<>(null, TenantTheme.defaultTheme(), fonts(), RenderContext.formatter("USD"),
						null)).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> new RenderContext<>("m", null, fonts(), RenderContext.formatter("USD"), null))
				.isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> new RenderContext<>("m", TenantTheme.defaultTheme(), null,
				RenderContext.formatter("USD"), null)).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> new RenderContext<>("m", TenantTheme.defaultTheme(), fonts(), null, null))
				.isInstanceOf(NullPointerException.class);
	}

	private static RenderContext.Fonts fonts() {
		return new RenderContext.Fonts(new Font(Font.HELVETICA, 10), new Font(Font.HELVETICA, 10, Font.BOLD),
				new Font(Font.HELVETICA, 10, Font.ITALIC));
	}
}
