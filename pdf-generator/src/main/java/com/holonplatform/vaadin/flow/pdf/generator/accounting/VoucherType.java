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

/**
 * What kind of transaction a {@link Voucher} records.
 *
 * @since 12.0.1
 */
public enum VoucherType {

	/** A general adjustment posted directly to the ledger. */
	JOURNAL("JOURNAL VOUCHER", "Journal"),

	/** Money leaving the business. */
	PAYMENT("PAYMENT VOUCHER", "Payment"),

	/** Money entering the business. */
	RECEIPT("RECEIPT VOUCHER", "Receipt"),

	/** A transfer between two of the business's own cash or bank accounts. */
	CONTRA("CONTRA VOUCHER", "Contra"),

	/** A purchase from a vendor. */
	PURCHASE("PURCHASE VOUCHER", "Purchase"),

	/** A sale to a customer. */
	SALES("SALES VOUCHER", "Sales");

	private final String title;
	private final String label;

	VoucherType(String title, String label) {
		this.title = title;
		this.label = label;
	}

	/**
	 * Gets the printed heading, e.g. {@code "JOURNAL VOUCHER"}.
	 * @return the title, never <code>null</code>
	 */
	public String title() {
		return title;
	}

	/**
	 * Gets the short caption used in the metadata strip.
	 * @return the label, never <code>null</code>
	 */
	public String label() {
		return label;
	}
}
