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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Reusable test fixtures so the PDF tests focus on rendering, not on data. */
final class TestInvoices {

	static final BigDecimal TAX_8_75 = new BigDecimal("0.0875");

	private TestInvoices() {
	}

	/** Standard invoice: 4 line items, single tax rate, USD, UPI QR. */
	static Invoice standardInvoice() {
		return invoice(false, upiPayment());
	}

	/** Standard quotation. */
	static Invoice standardQuotation() {
		return invoice(true, upiPayment());
	}

	/** Same as standard, but explicitly <em>no</em> payment info: exercises the "no QR" path. */
	static Invoice standardInvoiceWithoutPayment() {
		return invoice(false, null);
	}

	/** Edge case: no line items, no customer address, zero tax, SEPA QR. */
	static Invoice minimalInvoice() {
		return new Invoice("INV-MIN", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "Solo Customer", List.of(),
				List.of(), BigDecimal.ZERO, "EUR", false, sepaPayment());
	}

	/** Many line items: exercises table pagination across pages. */
	static Invoice longInvoice(int itemCount) {
		List<Invoice.LineItem> items = new ArrayList<>();
		for (int i = 0; i < itemCount; i++) {
			items.add(new Invoice.LineItem(
					"Item " + (i + 1) + " — long description to test wrapping behavior on small columns", i + 1,
					new BigDecimal((i + 1) * 7 + ".33")));
		}
		return new Invoice("INV-LONG-" + itemCount, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 7, 1),
				"Massive Customer", List.of("Line 1", "Line 2", "Line 3", "Line 4"), items, TAX_8_75, "USD", false,
				upiPayment());
	}

	/** Sample carrying an "online invoice URL" instead of a payment scheme. */
	static Invoice onlineInvoice() {
		return invoice(false, PaymentInfo.url("https://invoices.example.com/pay/INV-2026-0001"));
	}

	private static PaymentInfo upiPayment() {
		return PaymentInfo.upi(
				BarcodeService.UpiParams.of("acme@upi", "Acme Logistics, Inc.", "5248.82", "INV-2026-0001"));
	}

	private static PaymentInfo sepaPayment() {
		return PaymentInfo.sepa(new BarcodeService.SepaParams("DEUTDEFFXXX", "Acme Logistics GmbH",
				"DE89370400440532013000", new BigDecimal("4870.50"), "", "RF18INV-2026-0001",
				"Invoice INV-2026-0001"));
	}

	private static Invoice invoice(boolean quotation, PaymentInfo payment) {
		return new Invoice(quotation ? "QUO-2026-0001" : "INV-2026-0001", LocalDate.of(2026, 9, 26),
				quotation ? null : LocalDate.of(2026, 10, 26), "Globex Corporation",
				List.of("Attn: Accounts Payable", "500 Market Street, Suite 2200", "San Francisco, CA 94105",
						"United States"),
				List.of(new Invoice.LineItem("Onboarding & setup", 1, new BigDecimal("1500.00")),
						new Invoice.LineItem("Monthly subscription (Pro)", 3, new BigDecimal("249.00")),
						new Invoice.LineItem("Premium support pack", 1, new BigDecimal("79.50")),
						new Invoice.LineItem("On-site workshop (2 days)", 2, new BigDecimal("1250.00"))),
				TAX_8_75, "USD", quotation, payment);
	}
}
