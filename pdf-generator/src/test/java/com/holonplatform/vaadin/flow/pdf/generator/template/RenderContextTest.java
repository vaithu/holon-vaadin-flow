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

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.openpdf.text.Font;

import com.holonplatform.vaadin.flow.pdf.generator.Invoice;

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
	void tax_label_uses_fraction_multiplied_to_percent() {
		assertThat(makeContext(new BigDecimal("0.0875")).formatTaxLabel()).isEqualTo("Tax (8.75%)");
	}

	@Test
	void tax_label_drops_trailing_zeros() {
		assertThat(makeContext(new BigDecimal("0.10")).formatTaxLabel()).isEqualTo("Tax (10%)");
	}

	@Test
	void tax_label_handles_null_rate() {
		assertThat(makeContext(null).formatTaxLabel()).isEqualTo("Tax");
	}

	private static RenderContext makeContext(BigDecimal taxRate) {
		Invoice invoice = new Invoice("T", LocalDate.now(), LocalDate.now().plusDays(30), "T", List.of(), List.of(),
				taxRate, "USD", false);
		RenderContext.Fonts fonts = new RenderContext.Fonts(new Font(Font.HELVETICA, 10),
				new Font(Font.HELVETICA, 10, Font.BOLD), new Font(Font.HELVETICA, 10, Font.ITALIC));
		return new RenderContext(invoice, fonts, NumberFormat.getNumberInstance(Locale.US), null);
	}
}
