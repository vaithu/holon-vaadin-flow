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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class InvoiceTest {

	private static final BigDecimal TAX_8_75 = new BigDecimal("0.0875");

	@Test
	void lineItem_total_multiplies_quantity_and_unit_price() {
		Invoice.LineItem item = new Invoice.LineItem("Widget", 3, new BigDecimal("10.00"));
		assertThat(item.lineTotal()).isEqualByComparingTo("30.00");
	}

	@Test
	void subtotal_sums_all_line_totals() {
		assertThat(invoice(false).subtotal()).isEqualByComparingTo("119.50");
	}

	@Test
	void taxAmount_uses_invoice_rate() {
		// 119.50 * 0.0875 = 10.45625 -> HALF_UP -> 10.46
		assertThat(invoice(false).taxAmount()).isEqualByComparingTo("10.46");
	}

	@Test
	void total_adds_subtotal_and_tax() {
		assertThat(invoice(false).total()).isEqualByComparingTo("129.96");
	}

	@Test
	void quotation_title_changes() {
		assertThat(invoice(true).title()).isEqualTo("QUOTATION");
		assertThat(invoice(false).title()).isEqualTo("INVOICE");
	}

	@Test
	void invoice_can_carry_null_due_date_for_quotations() {
		assertThat(invoice(true).dueDate()).isNull();
	}

	@Test
	void due_date_is_carried_verbatim() {
		assertThat(invoice(false).dueDate()).isEqualTo(LocalDate.of(2026, 9, 26).plusDays(30));
	}

	@Test
	void empty_line_items_yield_zero_totals() {
		Invoice inv = new Invoice("INV-EMPTY", LocalDate.now(), LocalDate.now().plusDays(30), "X", List.of(),
				List.of(), TAX_8_75, "USD", false);
		assertThat(inv.subtotal()).isEqualByComparingTo("0.00");
		assertThat(inv.taxAmount()).isEqualByComparingTo("0.00");
		assertThat(inv.total()).isEqualByComparingTo("0.00");
	}

	@Test
	void null_tax_rate_yields_zero_tax_instead_of_failing() {
		Invoice inv = new Invoice("INV-NOTAX", LocalDate.now(), null, "X", null, List.of(
				new Invoice.LineItem("A", 2, new BigDecimal("50.00"))), null, "USD", false);
		assertThat(inv.taxAmount()).isEqualByComparingTo("0.00");
		assertThat(inv.total()).isEqualByComparingTo("100.00");
	}

	@Test
	void null_collections_are_normalized_to_empty() {
		Invoice inv = new Invoice("INV-NULLS", LocalDate.now(), null, "X", null, null, null, "USD", false);
		assertThat(inv.customerAddress()).isEmpty();
		assertThat(inv.items()).isEmpty();
	}

	@Test
	void invalid_invoices_are_rejected_at_construction() {
		assertThatThrownBy(() -> new Invoice("  ", LocalDate.now(), null, "X", null, null, null, "USD", false))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("number");
		assertThatThrownBy(() -> new Invoice("INV-1", null, null, "X", null, null, null, "USD", false))
				.isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> new Invoice("INV-1", LocalDate.now(), null, "X", null, null, null, "", false))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Currency");
		assertThatThrownBy(() -> new Invoice.LineItem("A", -1, BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("negative");
	}

	@Test
	void line_item_list_is_defensively_copied() {
		List<Invoice.LineItem> items = new java.util.ArrayList<>();
		items.add(new Invoice.LineItem("A", 1, new BigDecimal("10.00")));
		Invoice inv = new Invoice("INV-COPY", LocalDate.now(), null, "X", null, items, null, "USD", false);
		items.add(new Invoice.LineItem("B", 1, new BigDecimal("999.00")));
		assertThat(inv.items()).hasSize(1);
		assertThat(inv.total()).isEqualByComparingTo("10.00");
	}

	private static Invoice invoice(boolean isQuotation) {
		return new Invoice(isQuotation ? "QUO-1" : "INV-1", LocalDate.of(2026, 9, 26),
				isQuotation ? null : LocalDate.of(2026, 10, 26), "Globex", List.of("1 Main St"),
				List.of(new Invoice.LineItem("A", 1, new BigDecimal("10.00")),
						new Invoice.LineItem("B", 3, new BigDecimal("10.00")),
						new Invoice.LineItem("C", 1, new BigDecimal("79.50"))),
				TAX_8_75, "USD", isQuotation);
	}
}
