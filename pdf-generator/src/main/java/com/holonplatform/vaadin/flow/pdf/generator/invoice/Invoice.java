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

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Immutable invoice / quotation model handed to an
 * {@link com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate} for rendering.
 *
 * <p>
 * Monetary amounts are always normalised to a scale of 2 using
 * {@link RoundingMode#HALF_UP}.
 *
 * @param number Invoice / quotation identifier (e.g. {@code "INV-2026-0001"}), not
 *        <code>null</code> and not blank
 * @param issueDate date the document was issued, not <code>null</code>
 * @param dueDate payment due date, may be <code>null</code> (typically for quotations)
 * @param customerName bill-to customer / prospect name, not <code>null</code>
 * @param customerAddress multi-line address, one entry per line, not <code>null</code>
 * @param items line items, not <code>null</code>
 * @param taxRate tax rate as a decimal fraction (e.g. {@code 0.07} for 7%), may be
 *        <code>null</code> to omit tax
 * @param currency ISO 4217 currency code (e.g. {@code "USD"}), not <code>null</code>
 * @param isQuotation <code>true</code> for a quotation, <code>false</code> for an invoice
 * @param payment optional payment information; when set, templates may embed a payment QR code
 *
 * @since 12.0.1
 */
public record Invoice(String number, LocalDate issueDate, LocalDate dueDate, String customerName,
		List<String> customerAddress, List<LineItem> items, BigDecimal taxRate, String currency,
		boolean isQuotation, PaymentInfo payment) implements Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	public Invoice {
		if (number == null || number.isBlank()) {
			throw new IllegalArgumentException("Invoice number must not be null or blank");
		}
		Objects.requireNonNull(issueDate, "Issue date must not be null");
		Objects.requireNonNull(customerName, "Customer name must not be null");
		if (currency == null || currency.isBlank()) {
			throw new IllegalArgumentException("Currency must not be null or blank");
		}
		// defensive copies: the record must stay immutable even if the caller mutates its lists
		customerAddress = (customerAddress == null) ? List.of() : List.copyOf(customerAddress);
		items = (items == null) ? List.of() : List.copyOf(items);
	}

	/**
	 * Constructor for callers that do not supply payment information.
	 * @param number the invoice number, not <code>null</code>
	 * @param issueDate the issue date, not <code>null</code>
	 * @param dueDate the due date, may be <code>null</code>
	 * @param customerName the customer name, not <code>null</code>
	 * @param customerAddress the customer address lines, may be <code>null</code>
	 * @param items the line items, may be <code>null</code>
	 * @param taxRate the tax rate, may be <code>null</code>
	 * @param currency the currency code, not <code>null</code>
	 * @param isQuotation whether this is a quotation
	 */
	public Invoice(String number, LocalDate issueDate, LocalDate dueDate, String customerName,
			List<String> customerAddress, List<LineItem> items, BigDecimal taxRate, String currency,
			boolean isQuotation) {
		this(number, issueDate, dueDate, customerName, customerAddress, items, taxRate, currency, isQuotation, null);
	}

	/**
	 * A single invoice line.
	 * @param description the line description, not <code>null</code>
	 * @param quantity the quantity, must not be negative
	 * @param unitPrice the unit price, not <code>null</code>
	 */
	public record LineItem(String description, int quantity, BigDecimal unitPrice) implements Serializable {

		public LineItem {
			Objects.requireNonNull(description, "Line item description must not be null");
			Objects.requireNonNull(unitPrice, "Line item unit price must not be null");
			if (quantity < 0) {
				throw new IllegalArgumentException("Line item quantity must not be negative");
			}
		}

		/**
		 * Gets the extended amount for this line, i.e. {@code unitPrice * quantity}.
		 * @return the line total, never <code>null</code>
		 */
		public BigDecimal lineTotal() {
			return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
		}
	}

	/**
	 * Gets the sum of every {@link LineItem#lineTotal()}.
	 * @return the subtotal, never <code>null</code>
	 */
	public BigDecimal subtotal() {
		return items.stream().map(LineItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the tax due on the {@link #subtotal()}. Returns zero when no {@link #taxRate()} is set.
	 * @return the tax amount, never <code>null</code>
	 */
	public BigDecimal taxAmount() {
		if (taxRate == null) {
			return BigDecimal.ZERO.setScale(MONETARY_SCALE);
		}
		return subtotal().multiply(taxRate).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the grand total, i.e. {@link #subtotal()} plus {@link #taxAmount()}.
	 * @return the total, never <code>null</code>
	 */
	public BigDecimal total() {
		return subtotal().add(taxAmount()).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the document heading to print, derived from {@link #isQuotation()}.
	 * @return either {@code "QUOTATION"} or {@code "INVOICE"}
	 */
	public String title() {
		return isQuotation ? "QUOTATION" : "INVOICE";
	}
}
