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
 * How a payment reached the business.
 *
 * @since 12.0.1
 */
public enum PaymentMethod {

	/** Physical currency. */
	CASH("Cash"),

	/** A written order on a bank account. */
	CHEQUE("Cheque"),

	/** A direct credit to the bank account. */
	BANK_TRANSFER("Bank transfer"),

	/** A debit or credit card charge. */
	CARD("Card"),

	/** An Indian Unified Payments Interface transfer. */
	UPI("UPI"),

	/** A Euro area SEPA credit transfer. */
	SEPA("SEPA transfer"),

	/** A hosted payment gateway. */
	ONLINE("Online payment"),

	/** Settlement against a credit note or another open item rather than in money. */
	OFFSET("Offset"),

	/** Anything else. */
	OTHER("Other");

	private final String label;

	PaymentMethod(String label) {
		this.label = label;
	}

	/**
	 * Gets the printed caption for this method.
	 * @return the label, never <code>null</code>
	 */
	public String label() {
		return label;
	}
}
