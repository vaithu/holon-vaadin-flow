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
package com.holonplatform.vaadin.flow.pdf.generator.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;

/** Arithmetic, validation and description behaviour of {@link BusinessDocument}. */
class BusinessDocumentTest {

	private static final DocumentContext CONTEXT = new DocumentContext(TenantTheme.defaultTheme("test"),
			java.text.NumberFormat.getCurrencyInstance(java.util.Locale.US), null);

	@Test
	void subtotal_sums_the_line_totals() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 3, new BigDecimal("10.00")).item("B", 2, new BigDecimal("5.50")).build();

		assertThat(document.subtotal()).isEqualByComparingTo("41.00");
	}

	@Test
	void tax_and_total_derive_from_the_subtotal() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 1, new BigDecimal("100.00")).taxPercent(23).build();

		assertThat(document.taxAmount()).isEqualByComparingTo("23.00");
		assertThat(document.total()).isEqualByComparingTo("123.00");
		assertThat(document.taxLabel()).isEqualTo("Tax (23%)");
	}

	@Test
	void a_fractional_tax_rate_prints_without_trailing_zeros() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 1, new BigDecimal("100.00")).taxPercent(13.5).build();

		assertThat(document.taxLabel()).isEqualTo("Tax (13.5%)");
	}

	@Test
	void monetary_amounts_round_half_up_to_two_places() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", new BigDecimal("3"), new BigDecimal("0.335")).build();

		assertThat(document.subtotal()).isEqualByComparingTo("1.01");
	}

	@Test
	void a_fractional_quantity_prints_its_fraction_and_a_whole_one_does_not() {
		assertThat(new LineItem("A", new BigDecimal("2.50"), BigDecimal.ONE).formattedQuantity()).isEqualTo("2.5");
		assertThat(new LineItem("A", new BigDecimal("3.00"), BigDecimal.ONE).formattedQuantity()).isEqualTo("3");
	}

	@Test
	void a_payable_document_defaults_to_thirty_day_terms() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").issuedOn(LocalDate.of(2026, 1, 1))
				.billTo("Customer").item("A", 1, BigDecimal.ONE).build();

		assertThat(document.dueDate()).isEqualTo(LocalDate.of(2026, 1, 31));
	}

	@Test
	void a_non_payable_document_has_no_implied_due_date() {
		BusinessDocument document = BusinessDocument.quotation("QUO-1").issuedOn(LocalDate.of(2026, 1, 1))
				.billTo("Customer").item("A", 1, BigDecimal.ONE).build();

		assertThat(document.dueDate()).isNull();
	}

	@Test
	void dueInDays_counts_from_the_issue_date() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").issuedOn(LocalDate.of(2026, 3, 1))
				.dueInDays(14).billTo("Customer").item("A", 1, BigDecimal.ONE).build();

		assertThat(document.dueDate()).isEqualTo(LocalDate.of(2026, 3, 15));
	}

	@Test
	void the_currency_defaults_when_unset_and_drives_the_generator() {
		BusinessDocument document = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 1, BigDecimal.ONE).currency(null).build();

		assertThat(document.currency()).isEqualTo(BusinessDocument.DEFAULT_CURRENCY);
		assertThat(document.currencyCode()).isEqualTo(BusinessDocument.DEFAULT_CURRENCY);
	}

	@Test
	void a_document_without_lines_is_rejected() {
		assertThatThrownBy(() -> BusinessDocument.invoice("INV-1").billTo("Customer").build())
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least one line item");
	}

	@Test
	void a_blank_number_is_rejected() {
		assertThatThrownBy(
				() -> BusinessDocument.invoice("  ").billTo("Customer").item("A", 1, BigDecimal.ONE).build())
						.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must not be null or blank");
	}

	@Test
	void a_missing_bill_to_party_is_rejected() {
		assertThatThrownBy(() -> BusinessDocument.invoice("INV-1").item("A", 1, BigDecimal.ONE).build())
				.isInstanceOf(NullPointerException.class).hasMessageContaining("Bill-to party");
	}

	@Test
	void a_negative_tax_rate_is_rejected() {
		assertThatThrownBy(() -> BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 1, BigDecimal.ONE).taxRate(new BigDecimal("-0.1")).build())
						.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must not be negative");
	}

	@Test
	void a_negative_quantity_is_rejected() {
		assertThatThrownBy(() -> new LineItem("A", new BigDecimal("-1"), BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must not be negative");
	}

	@Test
	void the_line_list_is_defensively_copied() {
		List<LineItem> items = new java.util.ArrayList<>();
		items.add(new LineItem("A", BigDecimal.ONE, new BigDecimal("10.00")));
		BusinessDocument document = BusinessDocument.invoice("INV-1").billTo("Customer").items(items).build();

		items.add(new LineItem("B", BigDecimal.ONE, new BigDecimal("99.00")));

		assertThat(document.items()).hasSize(1);
		assertThatThrownBy(() -> document.items().add(items.get(0)))
				.isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void every_kind_describes_a_renderable_view() {
		for (DocumentKind kind : DocumentKind.values()) {
			BusinessDocument document = BusinessDocument.builder(kind, "DOC-1").billTo("Customer")
					.item("A", 2, new BigDecimal("12.50")).taxPercent(10).build();

			DocumentView view = document.describe(CONTEXT);

			assertThat(view.title()).as("title for %s", kind).isEqualTo(kind.title());
			assertThat(view.reference()).isEqualTo("DOC-1");
			assertThat(view.parties()).isNotEmpty();
			assertThat(view.table().rows()).hasSize(1);
			assertThat(view.table().rows().get(0).cells()).hasSameSizeAs(view.table().columns());
		}
	}

	@Test
	void a_delivery_note_prints_quantities_but_no_prices() {
		BusinessDocument note = BusinessDocument.deliveryNote("DN-1").billTo("Customer")
				.item("Widget", 4, new BigDecimal("99.00")).build();

		DocumentView view = note.describe(CONTEXT);

		assertThat(view.table().columns()).extracting(DocumentView.Column::heading)
				.containsExactly("Description", "Qty");
		assertThat(view.totals()).isEmpty();
	}

	@Test
	void a_priced_document_prints_subtotal_tax_and_grand_total() {
		DocumentView view = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 1, new BigDecimal("100.00")).taxPercent(23).build().describe(CONTEXT);

		assertThat(view.totals()).extracting(DocumentView.Total::label).containsExactly("Subtotal", "Tax (23%)",
				"AMOUNT DUE");
		assertThat(view.totals().get(2).emphasised()).isTrue();
	}

	@Test
	void a_zero_tax_rate_omits_the_tax_line() {
		DocumentView view = BusinessDocument.invoice("INV-1").billTo("Customer")
				.item("A", 1, new BigDecimal("100.00")).build().describe(CONTEXT);

		assertThat(view.totals()).extracting(DocumentView.Total::label).containsExactly("Subtotal", "AMOUNT DUE");
	}

	@Test
	void a_ship_to_party_adds_a_second_address_block() {
		DocumentView view = BusinessDocument.invoice("INV-1").billTo("Customer")
				.shipTo(Party.of("Warehouse", "Dock 4")).item("A", 1, BigDecimal.ONE).build().describe(CONTEXT);

		assertThat(view.parties()).extracting(DocumentView.Party::caption).containsExactly("BILL TO", "SHIP TO");
	}

	@Test
	void a_purchase_order_addresses_the_vendor_not_the_customer() {
		DocumentView view = BusinessDocument.purchaseOrder("PO-1").billTo("Supplier").item("A", 1, BigDecimal.ONE)
				.build().describe(CONTEXT);

		assertThat(view.parties()).extracting(DocumentView.Party::caption).containsExactly("VENDOR");
	}

	@Test
	void a_credit_note_labels_its_total_as_a_credit() {
		assertThat(DocumentKind.CREDIT_NOTE.totalLabel()).isEqualTo("TOTAL CREDITED");
		assertThat(DocumentKind.INVOICE.totalLabel()).isEqualTo("AMOUNT DUE");
		assertThat(DocumentKind.QUOTATION.totalLabel()).isEqualTo("TOTAL");
	}

	@Test
	void a_party_carries_its_tax_id_and_email_into_the_address_block() {
		DocumentView.Party block = Party.of("Acme", "1 Main St").withTaxId("IE123").withEmail("ap@acme.test")
				.asBlock("BILL TO");

		assertThat(block.lines()).containsExactly("1 Main St", "Tax ID IE123", "ap@acme.test");
	}

	@Test
	void a_blank_party_name_is_rejected() {
		assertThatThrownBy(() -> Party.of(" ")).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("must not be null or blank");
	}
}
