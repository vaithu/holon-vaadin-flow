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
package com.holonplatform.vaadin.flow.pdf.generator.accounting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;

/** Arithmetic, validation and description behaviour of the accounting domains. */
class AccountingDocumentsTest {

	private static final DocumentContext CONTEXT = new DocumentContext(TenantTheme.defaultTheme("test"),
			NumberFormat.getCurrencyInstance(Locale.US), null);

	// --- Receipt -------------------------------------------------------------------------------

	@Test
	void a_receipt_sums_its_allocations_and_reports_what_is_held_on_account() {
		Receipt receipt = Receipt.number("RCP-1").from("Customer")
				.paid(new BigDecimal("100.00"), PaymentMethod.CASH).against("INV-1", new BigDecimal("60.00"))
				.against("INV-2", new BigDecimal("30.00")).build();

		assertThat(receipt.allocatedAmount()).isEqualByComparingTo("90.00");
		assertThat(receipt.unappliedAmount()).isEqualByComparingTo("10.00");
	}

	@Test
	void an_unallocated_receipt_holds_nothing_on_account_and_still_prints_a_row() {
		Receipt receipt = Receipt.number("RCP-1").from("Customer").paid(new BigDecimal("100.00")).build();

		assertThat(receipt.unappliedAmount()).isEqualByComparingTo("0.00");
		assertThat(receipt.describe(CONTEXT).table().rows()).hasSize(1);
	}

	@Test
	void a_receipt_with_no_remaining_balance_is_settled_in_full() {
		assertThat(Receipt.number("RCP-1").from("C").paid(BigDecimal.TEN).build().isSettledInFull()).isTrue();
		assertThat(Receipt.number("RCP-1").from("C").paid(BigDecimal.TEN).balanceRemaining(BigDecimal.ONE).build()
				.isSettledInFull()).isFalse();
	}

	@Test
	void a_receipt_describes_the_payer_the_method_and_the_amount_received() {
		DocumentView view = Receipt.number("RCP-1").on(LocalDate.of(2026, 5, 4)).from("Customer")
				.paid(new BigDecimal("100.00"), PaymentMethod.BANK_TRANSFER).transactionReference("FT1").build()
				.describe(CONTEXT);

		assertThat(view.title()).isEqualTo("PAYMENT RECEIPT");
		assertThat(view.meta()).extracting(DocumentView.Meta::label).contains("Payment date", "Method",
				"Transaction ref");
		assertThat(view.parties()).extracting(DocumentView.Party::caption).containsExactly("RECEIVED FROM");
		assertThat(view.totals()).extracting(DocumentView.Total::label).contains("AMOUNT RECEIVED");
	}

	@Test
	void a_negative_receipt_amount_is_rejected() {
		assertThatThrownBy(() -> Receipt.number("RCP-1").from("C").paid(new BigDecimal("-1")).build())
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must not be negative");
	}

	// --- Statement -----------------------------------------------------------------------------

	@Test
	void a_statement_closes_at_opening_plus_charges_less_credits() {
		Statement statement = Statement.number("STM-1").forCustomer("Customer")
				.openingBalance(new BigDecimal("100.00"))
				.charge(LocalDate.of(2026, 1, 5), "INV-1", "Services", new BigDecimal("250.00"))
				.credit(LocalDate.of(2026, 1, 20), "RCP-1", "Payment", new BigDecimal("150.00")).build();

		assertThat(statement.totalCharges()).isEqualByComparingTo("250.00");
		assertThat(statement.totalCredits()).isEqualByComparingTo("150.00");
		assertThat(statement.closingBalance()).isEqualByComparingTo("200.00");
	}

	@Test
	void a_statement_brackets_its_entries_with_brought_and_carried_forward_rows() {
		DocumentView view = Statement.number("STM-1").forCustomer("Customer")
				.openingBalance(new BigDecimal("100.00"))
				.charge(LocalDate.of(2026, 1, 5), "INV-1", "Services", new BigDecimal("250.00")).build()
				.describe(CONTEXT);

		assertThat(view.table().rows()).hasSize(3);
		assertThat(view.table().rows().get(0).emphasised()).isTrue();
		assertThat(view.table().rows().get(0).cells()).contains("Balance brought forward");
		assertThat(view.table().rows().get(2).cells()).contains("Balance carried forward");
	}

	@Test
	void the_statement_running_balance_accumulates_down_the_page() {
		DocumentView view = Statement.number("STM-1").forCustomer("Customer").openingBalance(new BigDecimal("0.00"))
				.charge(LocalDate.of(2026, 1, 5), "INV-1", "A", new BigDecimal("100.00"))
				.charge(LocalDate.of(2026, 1, 6), "INV-2", "B", new BigDecimal("50.00")).build().describe(CONTEXT);

		// last cell of each row is the running balance
		assertThat(lastCell(view, 1)).isEqualTo(CONTEXT.money(new BigDecimal("100.00")));
		assertThat(lastCell(view, 2)).isEqualTo(CONTEXT.money(new BigDecimal("150.00")));
	}

	@Test
	void ageing_buckets_appear_above_the_balance_due() {
		DocumentView view = Statement.number("STM-1").forCustomer("Customer")
				.ageing("Current", new BigDecimal("10.00")).ageing("31-60 days", new BigDecimal("5.00")).build()
				.describe(CONTEXT);

		assertThat(view.totals()).extracting(DocumentView.Total::label).containsExactly("Charges", "Credits",
				"Ageing \u00b7 Current", "Ageing \u00b7 31-60 days", "BALANCE DUE");
	}

	@Test
	void a_statement_entry_that_is_both_a_charge_and_a_credit_is_rejected() {
		assertThatThrownBy(() -> new Statement.Entry(LocalDate.now(), "R", "D", BigDecimal.ONE, BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not both");
	}

	@Test
	void a_statement_entry_that_is_neither_a_charge_nor_a_credit_is_rejected() {
		assertThatThrownBy(() -> new Statement.Entry(LocalDate.now(), "R", "D", null, null))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("either a charge or a credit");
	}

	// --- Voucher -------------------------------------------------------------------------------

	@Test
	void a_balanced_voucher_builds_and_reports_itself_as_balanced() {
		Voucher voucher = Voucher.number("JV-1", VoucherType.JOURNAL).debit("1200", "Receivables", BigDecimal.TEN)
				.credit("4000", "Revenue", BigDecimal.TEN).build();

		assertThat(voucher.isBalanced()).isTrue();
		assertThat(voucher.totalDebits()).isEqualByComparingTo("10.00");
		assertThat(voucher.totalCredits()).isEqualByComparingTo("10.00");
	}

	@Test
	void an_unbalanced_voucher_refuses_to_build() {
		assertThatThrownBy(() -> Voucher.number("JV-1", VoucherType.JOURNAL).debit("1200", "R", BigDecimal.TEN)
				.credit("4000", "Rev", BigDecimal.ONE).build()).isInstanceOf(IllegalStateException.class)
						.hasMessageContaining("does not balance");
	}

	@Test
	void an_unbalanced_voucher_can_still_be_printed_as_a_draft() {
		Voucher draft = Voucher.number("JV-1", VoucherType.JOURNAL).debit("1200", "R", BigDecimal.TEN)
				.credit("4000", "Rev", BigDecimal.ONE).buildUnbalanced();

		assertThat(draft.isBalanced()).isFalse();
		assertThat(draft.describe(CONTEXT).totals()).extracting(DocumentView.Total::label)
				.contains("OUT OF BALANCE");
	}

	@Test
	void a_voucher_prints_its_type_title_and_approval_lines() {
		DocumentView view = Voucher.number("PV-1", VoucherType.PAYMENT).narration("Rent for March")
				.debit("6000", "Rent", BigDecimal.TEN).credit("1000", "Bank", BigDecimal.TEN)
				.approval("Prepared by").approval("Approved by").build().describe(CONTEXT);

		assertThat(view.title()).isEqualTo("PAYMENT VOUCHER");
		assertThat(view.meta()).extracting(DocumentView.Meta::value).contains("Payment", "Rent for March");
		assertThat(view.notes()).hasSize(2).allMatch(note -> note.contains("______"));
	}

	@Test
	void a_voucher_posting_on_both_sides_is_rejected() {
		assertThatThrownBy(() -> new Voucher.Entry("1000", "Bank", BigDecimal.ONE, BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not both");
	}

	// --- Dunning letter ------------------------------------------------------------------------

	@Test
	void a_dunning_letter_totals_what_is_overdue_and_ages_the_oldest_item() {
		DunningLetter letter = DunningLetter.reference("DUN-1", DunningLevel.FINAL_NOTICE)
				.on(LocalDate.of(2026, 4, 30)).to("Customer")
				.overdue("INV-1", LocalDate.of(2026, 3, 31), new BigDecimal("100.00"))
				.overdue("INV-2", LocalDate.of(2026, 4, 20), new BigDecimal("50.00")).build();

		assertThat(letter.totalOverdue()).isEqualByComparingTo("150.00");
		assertThat(letter.oldestDaysOverdue()).isEqualTo(30);
	}

	@Test
	void a_dunning_letter_uses_the_levels_wording_when_no_body_is_written() {
		DocumentView view = DunningLetter.reference("DUN-1", DunningLevel.REMINDER).to("Customer")
				.overdue("INV-1", LocalDate.now().minusDays(5), BigDecimal.TEN).build().describe(CONTEXT);

		assertThat(view.title()).isEqualTo("PAYMENT REMINDER");
		assertThat(view.notes()).first().asString().isEqualTo(DunningLevel.REMINDER.body());
	}

	@Test
	void a_written_body_replaces_the_levels_wording() {
		DocumentView view = DunningLetter.reference("DUN-1", DunningLevel.REMINDER).to("Customer")
				.overdue("INV-1", LocalDate.now().minusDays(5), BigDecimal.TEN).body("Our own wording.").build()
				.describe(CONTEXT);

		assertThat(view.notes()).first().asString().isEqualTo("Our own wording.");
	}

	@Test
	void an_item_with_no_due_date_reports_an_unknown_age() {
		assertThat(new DunningLetter.OverdueDocument("INV-1", null, BigDecimal.TEN).daysOverdue(LocalDate.now()))
				.isEqualTo(-1);
	}

	@Test
	void a_dunning_letter_with_nothing_overdue_is_rejected() {
		assertThatThrownBy(() -> DunningLetter.reference("DUN-1", DunningLevel.REMINDER).to("Customer").build())
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least one overdue document");
	}

	// --- Trial balance -------------------------------------------------------------------------

	@Test
	void a_balanced_trial_balance_reports_no_difference() {
		TrialBalance trialBalance = TrialBalance.asAt(LocalDate.of(2026, 3, 31))
				.debit("1000", "Bank", new BigDecimal("500.00")).credit("3000", "Capital", new BigDecimal("500.00"))
				.build();

		assertThat(trialBalance.isBalanced()).isTrue();
		assertThat(trialBalance.difference()).isEqualByComparingTo("0.00");
		assertThat(trialBalance.describe(CONTEXT).totals()).extracting(DocumentView.Total::label)
				.contains("BALANCED");
	}

	@Test
	void an_out_of_balance_ledger_reports_its_difference() {
		TrialBalance trialBalance = TrialBalance.asAt(LocalDate.of(2026, 3, 31))
				.debit("1000", "Bank", new BigDecimal("500.00")).credit("3000", "Capital", new BigDecimal("400.00"))
				.build();

		assertThat(trialBalance.isBalanced()).isFalse();
		assertThat(trialBalance.difference()).isEqualByComparingTo("100.00");
		assertThat(trialBalance.describe(CONTEXT).totals()).extracting(DocumentView.Total::label)
				.contains("DIFFERENCE");
	}

	@Test
	void an_account_sitting_on_both_sides_is_rejected() {
		assertThatThrownBy(() -> new TrialBalance.Account("1000", "Bank", BigDecimal.ONE, BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("not both");
	}

	@Test
	void an_empty_trial_balance_is_rejected() {
		assertThatThrownBy(() -> TrialBalance.asAt(LocalDate.now()).build())
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least one account");
	}

	// --- Tax summary ---------------------------------------------------------------------------

	@Test
	void tax_and_gross_derive_from_the_taxable_base_and_rate() {
		TaxSummary.TaxBucket bucket = new TaxSummary.TaxBucket("Standard", new BigDecimal("0.23"),
				new BigDecimal("100.00"));

		assertThat(bucket.taxAmount()).isEqualByComparingTo("23.00");
		assertThat(bucket.grossAmount()).isEqualByComparingTo("123.00");
		assertThat(bucket.formattedRate()).isEqualTo("23%");
	}

	@Test
	void a_fractional_rate_prints_its_fraction() {
		assertThat(new TaxSummary.TaxBucket("Reduced", new BigDecimal("0.135"), BigDecimal.TEN).formattedRate())
				.isEqualTo("13.5%");
	}

	@Test
	void a_tax_summary_totals_every_band() {
		TaxSummary summary = TaxSummary.period(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31))
				.bucketPercent("Standard", 23, new BigDecimal("100.00"))
				.bucketPercent("Zero", 0, new BigDecimal("50.00")).build();

		assertThat(summary.totalTaxable()).isEqualByComparingTo("150.00");
		assertThat(summary.totalTax()).isEqualByComparingTo("23.00");
		assertThat(summary.totalGross()).isEqualByComparingTo("173.00");
		assertThat(summary.describe(CONTEXT).totals()).extracting(DocumentView.Total::label)
				.containsExactly("Total taxable", "Total gross", "TAX PAYABLE");
	}

	@Test
	void a_period_running_backwards_is_rejected() {
		assertThatThrownBy(() -> TaxSummary.period(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 1, 1))
				.bucketPercent("Standard", 23, BigDecimal.TEN).build()).isInstanceOf(IllegalArgumentException.class)
						.hasMessageContaining("precedes period start");
	}

	private static String lastCell(DocumentView view, int rowIndex) {
		java.util.List<String> cells = view.table().rows().get(rowIndex).cells();
		return cells.get(cells.size() - 1);
	}
}
