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

/**
 * What a {@link BusinessDocument} actually is.
 *
 * <p>
 * Every value here prints the same structure — parties, priced lines, totals — and differs only in
 * wording, in which date matters and in whether money is owed. Modelling that as an enum rather
 * than as seven near-identical classes is what lets one record and four layouts cover the whole
 * commercial document set.
 *
 * @since 12.0.1
 */
public enum DocumentKind {

	/** A demand for payment for goods or services delivered. */
	INVOICE("TAX INVOICE", "Due date", true, true, false),

	/** A priced offer, not yet a demand for payment. */
	QUOTATION("QUOTATION", "Valid until", false, true, false),

	/** A provisional invoice issued before delivery, typically for customs or prepayment. */
	PROFORMA("PROFORMA INVOICE", "Valid until", false, true, false),

	/** A reduction of what the customer owes, e.g. for a return or an overcharge. */
	CREDIT_NOTE("CREDIT NOTE", "Applied on", false, true, true),

	/** An increase of what the customer owes, e.g. for an undercharge. */
	DEBIT_NOTE("DEBIT NOTE", "Due date", true, true, false),

	/** A list of what was shipped; deliberately prints no prices. */
	DELIVERY_NOTE("DELIVERY NOTE", "Delivery date", false, false, false),

	/** An order placed with a vendor. */
	PURCHASE_ORDER("PURCHASE ORDER", "Required by", false, true, false);

	private final String title;
	private final String dateLabel;
	private final boolean payable;
	private final boolean priced;
	private final boolean credit;

	DocumentKind(String title, String dateLabel, boolean payable, boolean priced, boolean credit) {
		this.title = title;
		this.dateLabel = dateLabel;
		this.payable = payable;
		this.priced = priced;
		this.credit = credit;
	}

	/**
	 * Gets the printed heading, e.g. {@code "TAX INVOICE"}.
	 * @return the title, never <code>null</code>
	 */
	public String title() {
		return title;
	}

	/**
	 * Gets the caption for the document's second date, which is a due date on an invoice but a
	 * validity date on a quotation.
	 * @return the date caption, never <code>null</code>
	 */
	public String dateLabel() {
		return dateLabel;
	}

	/**
	 * Tells whether money is owed on this kind of document, and therefore whether a payment QR
	 * code and an "amount due" make sense.
	 * @return <code>true</code> when the document demands payment
	 */
	public boolean isPayable() {
		return payable;
	}

	/**
	 * Tells whether the document prints prices. A delivery note lists what moved, not what it
	 * cost.
	 * @return <code>true</code> when the document prints prices
	 */
	public boolean isPriced() {
		return priced;
	}

	/**
	 * Tells whether the document reduces what the customer owes, and should therefore print its
	 * total as a credit.
	 * @return <code>true</code> for a credit note
	 */
	public boolean isCredit() {
		return credit;
	}

	/**
	 * Gets the caption for the grand total line.
	 * @return the total caption, never <code>null</code>
	 */
	public String totalLabel() {
		if (credit) {
			return "TOTAL CREDITED";
		}
		return payable ? "AMOUNT DUE" : "TOTAL";
	}
}
