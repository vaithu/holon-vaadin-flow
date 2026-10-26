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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.DunningLetter;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.DunningLevel;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.PaymentMethod;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.Receipt;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.Statement;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.TaxSummary;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.TrialBalance;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.Voucher;
import com.holonplatform.vaadin.flow.pdf.generator.accounting.VoucherType;

/** Reusable fixtures so the PDF tests focus on rendering, not on data. */
public final class TestDocuments {

	public static final BigDecimal TAX_8_75 = new BigDecimal("0.0875");

	private TestDocuments() {
	}

	public static Party globex() {
		return Party.of("Globex Corporation", "Attn: Accounts Payable", "500 Market Street, Suite 2200",
				"San Francisco, CA 94105", "United States").withTaxId("US-94-2317741");
	}

	/** Standard invoice: 4 priced lines, single tax rate, USD, UPI QR. */
	public static BusinessDocument standardInvoice() {
		return priced(BusinessDocument.invoice("INV-2026-0001")).payment(upiPayment()).build();
	}

	/** Same as standard, but explicitly <em>no</em> payment info: exercises the "no QR" path. */
	public static BusinessDocument standardInvoiceWithoutPayment() {
		return priced(BusinessDocument.invoice("INV-2026-0002")).build();
	}

	/** Standard quotation: priced, but nothing owed yet. */
	public static BusinessDocument standardQuotation() {
		return priced(BusinessDocument.quotation("QUO-2026-0001")).build();
	}

	/** Credit note offsetting an earlier invoice. */
	public static BusinessDocument creditNote() {
		return BusinessDocument.creditNote("CRN-2026-0004").issuedOn(LocalDate.of(2026, 10, 2))
				.billTo(globex()).reference("INV-2026-0001").item("Returned workshop day", 1, new BigDecimal("1250.00"))
				.taxRate(TAX_8_75).currency("USD").note("Credited against the referenced invoice.").build();
	}

	/** Delivery note: quantities only, no prices at all. */
	public static BusinessDocument deliveryNote() {
		return BusinessDocument.deliveryNote("DN-2026-0019").issuedOn(LocalDate.of(2026, 9, 28))
				.dueOn(LocalDate.of(2026, 9, 30)).billTo(globex())
				.shipTo(Party.of("Globex Warehouse 4", "88 Dock Road", "Oakland, CA 94607"))
				.item("Server rack unit", 4, new BigDecimal("0.00"))
				.item("Patch cable, 2m", 40, new BigDecimal("0.00")).build();
	}

	/** Purchase order placed with a vendor. */
	public static BusinessDocument purchaseOrder() {
		return BusinessDocument.purchaseOrder("PO-2026-0311").issuedOn(LocalDate.of(2026, 9, 10))
				.dueOn(LocalDate.of(2026, 9, 24)).billTo(Party.of("Initech Supplies", "4 Industrial Way", "Reno, NV"))
				.item("Toner cartridge", 12, new BigDecimal("78.40")).taxPercent(7.5).currency("USD").build();
	}

	/** Edge case: one line, no address, zero tax, SEPA QR. */
	public static BusinessDocument minimalInvoice() {
		return BusinessDocument.invoice("INV-MIN").issuedOn(LocalDate.of(2026, 1, 1))
				.dueOn(LocalDate.of(2026, 1, 31)).billTo("Solo Customer")
				.item("One thing", 1, new BigDecimal("4870.50")).taxRate(BigDecimal.ZERO).currency("EUR")
				.payment(sepaPayment()).build();
	}

	/** Many priced lines: exercises table pagination across pages. */
	public static BusinessDocument longInvoice(int itemCount) {
		List<LineItem> items = new ArrayList<>();
		for (int i = 0; i < itemCount; i++) {
			items.add(new LineItem(
					"Item " + (i + 1) + " \u2014 long description to test wrapping behavior on small columns",
					BigDecimal.valueOf(i + 1L), new BigDecimal((i + 1) * 7 + ".33")));
		}
		return BusinessDocument.invoice("INV-LONG-" + itemCount).issuedOn(LocalDate.of(2026, 6, 1))
				.dueOn(LocalDate.of(2026, 7, 1))
				.billTo("Massive Customer", "Line 1", "Line 2", "Line 3", "Line 4").items(items).taxRate(TAX_8_75)
				.currency("USD").payment(upiPayment()).build();
	}

	/** Sample carrying a hosted document URL instead of a payment scheme. */
	public static BusinessDocument onlineInvoice() {
		return priced(BusinessDocument.invoice("INV-2026-0003"))
				.payment(PaymentInfo.url("https://invoices.example.com/pay/INV-2026-0003")).build();
	}

	/** Receipt allocating one payment across two open invoices. */
	public static Receipt receipt() {
		return Receipt.number("RCP-2026-0113").on(LocalDate.of(2026, 10, 14)).from(globex())
				.paid(new BigDecimal("4000.00"), PaymentMethod.BANK_TRANSFER).transactionReference("FT26101400291")
				.against("INV-2026-0001", LocalDate.of(2026, 9, 26), new BigDecimal("5248.82"),
						new BigDecimal("3500.00"))
				.against("INV-2026-0002", LocalDate.of(2026, 9, 28), new BigDecimal("900.00"),
						new BigDecimal("500.00"))
				.balanceRemaining(new BigDecimal("2148.82")).currency("USD").build();
	}

	/** Receipt with no allocations and nothing left owed. */
	public static Receipt unallocatedReceipt() {
		return Receipt.number("RCP-2026-0114").on(LocalDate.of(2026, 10, 15)).from("Walk-in Customer")
				.paid(new BigDecimal("120.00"), PaymentMethod.CASH).build();
	}

	/** Statement of account over one month, with ageing buckets and a SEPA QR. */
	public static Statement statement() {
		return Statement.number("STM-2026-10").forCustomer(globex())
				.period(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))
				.openingBalance(new BigDecimal("1200.00"))
				.charge(LocalDate.of(2026, 10, 4), "INV-2026-0001", "September consulting",
						new BigDecimal("5248.82"))
				.charge(LocalDate.of(2026, 10, 9), "INV-2026-0002", "Support pack", new BigDecimal("900.00"))
				.credit(LocalDate.of(2026, 10, 14), "RCP-2026-0113", "Payment received", new BigDecimal("4000.00"))
				.credit(LocalDate.of(2026, 10, 20), "CRN-2026-0004", "Credit note", new BigDecimal("1250.00"))
				.ageing("Current", new BigDecimal("900.00")).ageing("31-60 days", new BigDecimal("1198.82"))
				.currency("USD").payment(upiPayment()).build();
	}

	/** Balanced journal voucher with approval lines. */
	public static Voucher voucher() {
		return Voucher.number("JV-2026-0087", VoucherType.JOURNAL).on(LocalDate.of(2026, 10, 31))
				.narration("Accrual of October consulting revenue")
				.debit("1200", "Accounts receivable", new BigDecimal("5248.82"))
				.credit("4000", "Consulting revenue", new BigDecimal("4826.50"))
				.credit("2200", "Sales tax payable", new BigDecimal("422.32")).approval("Prepared by")
				.approval("Approved by").currency("USD").build();
	}

	/** Second-stage dunning letter chasing two overdue invoices. */
	public static DunningLetter dunningLetter() {
		return DunningLetter.reference("DUN-2026-0007", DunningLevel.SECOND_NOTICE).on(LocalDate.of(2026, 11, 15))
				.to(globex()).overdue("INV-2026-0001", LocalDate.of(2026, 10, 26), new BigDecimal("1748.82"))
				.overdue("INV-2026-0002", LocalDate.of(2026, 10, 28), new BigDecimal("400.00")).payWithinDays(14)
				.currency("USD").payment(upiPayment()).build();
	}

	/** Balanced trial balance. */
	public static TrialBalance trialBalance() {
		return TrialBalance.asAt(LocalDate.of(2026, 10, 31)).debit("1000", "Cash at bank", new BigDecimal("18400.00"))
				.debit("1200", "Accounts receivable", new BigDecimal("6198.82"))
				.debit("5000", "Salaries and wages", new BigDecimal("24000.00"))
				.credit("2000", "Accounts payable", new BigDecimal("3172.50"))
				.credit("2200", "Sales tax payable", new BigDecimal("422.32"))
				.credit("3000", "Share capital", new BigDecimal("10000.00"))
				.credit("4000", "Consulting revenue", new BigDecimal("35004.00")).currency("USD").build();
	}

	/** Quarterly tax summary across three rate bands. */
	public static TaxSummary taxSummary() {
		return TaxSummary.period(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30)).registration("IE1234567AB")
				.entity(Party.of("Northwind Trading Ltd", "3 Clarendon Row", "Dublin 2", "Ireland"))
				.bucketPercent("Standard rate supplies", 23, new BigDecimal("48200.00"))
				.bucketPercent("Reduced rate supplies", 13.5, new BigDecimal("6400.00"))
				.bucketPercent("Zero rated exports", 0, new BigDecimal("12000.00")).currency("EUR").build();
	}

	private static BusinessDocument.Builder priced(BusinessDocument.Builder builder) {
		return builder.issuedOn(LocalDate.of(2026, 9, 26)).dueInDays(30).billTo(globex())
				.item("Onboarding & setup", 1, new BigDecimal("1500.00"))
				.item("Monthly subscription (Pro)", 3, new BigDecimal("249.00"))
				.item("Premium support pack", 1, new BigDecimal("79.50"))
				.item("On-site workshop (2 days)", 2, new BigDecimal("1250.00")).taxRate(TAX_8_75).currency("USD");
	}

	private static PaymentInfo upiPayment() {
		return PaymentInfo
				.upi(BarcodeService.UpiParams.of("acme@upi", "Acme Logistics, Inc.", "5248.82", "INV-2026-0001"));
	}

	private static PaymentInfo sepaPayment() {
		return PaymentInfo.sepa(new BarcodeService.SepaParams("DEUTDEFFXXX", "Acme Logistics GmbH",
				"DE89370400440532013000", new BigDecimal("4870.50"), "", "RF18INV-2026-0001",
				"Invoice INV-2026-0001"));
	}
}
