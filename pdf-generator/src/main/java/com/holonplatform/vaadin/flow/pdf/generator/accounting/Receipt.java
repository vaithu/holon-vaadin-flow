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

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.holonplatform.vaadin.flow.pdf.generator.document.Party;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;

/**
 * Proof that money was received — the document a customer gets <em>after</em> paying, as opposed
 * to the invoice that asked them to pay.
 *
 * <p>
 * A receipt optionally allocates the payment across the documents it settles, which is what makes
 * it useful in accounts receivable rather than merely polite:
 *
 * <pre>
 * Receipt receipt = Receipt.number("RCP-2026-0113")
 *         .from(Party.of("Acme Ltd", "12 Harbour Road", "Dublin 2"))
 *         .paid(new BigDecimal("1845.00"), PaymentMethod.BANK_TRANSFER)
 *         .transactionReference("FT26031400291")
 *         .against("INV-2026-0042", LocalDate.of(2026, 2, 28), new BigDecimal("2000.00"),
 *                 new BigDecimal("1845.00"))
 *         .balanceRemaining(new BigDecimal("155.00"))
 *         .build();
 *
 * byte[] pdf = Documents.&lt;Receipt&gt;generator().generate(receipt);
 * </pre>
 *
 * @param number the receipt number, not <code>null</code> and not blank
 * @param paymentDate the date the money was received, not <code>null</code>
 * @param payer the party that paid, not <code>null</code>
 * @param amountPaid the amount received, not <code>null</code> and not negative
 * @param method how the money arrived, not <code>null</code>
 * @param transactionReference the bank or gateway reference, may be <code>null</code>
 * @param allocations what the payment settled, not <code>null</code>, possibly empty
 * @param balanceRemaining the balance still owed after this payment, may be <code>null</code>
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param notes closing prose lines, not <code>null</code>
 *
 * @since 12.0.1
 */
public record Receipt(String number, LocalDate paymentDate, Party payer, BigDecimal amountPaid, PaymentMethod method,
		String transactionReference, List<Allocation> allocations, BigDecimal balanceRemaining, String currency,
		List<String> notes) implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	public Receipt {
		Objects.requireNonNull(paymentDate, "Payment date must not be null");
		Objects.requireNonNull(payer, "Payer must not be null");
		Objects.requireNonNull(amountPaid, "Amount paid must not be null");
		if (number == null || number.isBlank()) {
			throw new IllegalArgumentException("Receipt number must not be null or blank");
		}
		if (amountPaid.signum() < 0) {
			throw new IllegalArgumentException("Amount paid must not be negative, was " + amountPaid);
		}
		method = (method == null) ? PaymentMethod.OTHER : method;
		allocations = (allocations == null) ? List.of() : List.copyOf(allocations);
		notes = (notes == null) ? List.of() : List.copyOf(notes);
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
	}

	/**
	 * A share of this payment applied to one open document.
	 *
	 * @param documentNumber the settled document number, not <code>null</code> and not blank
	 * @param documentDate the settled document date, may be <code>null</code>
	 * @param documentTotal the full amount of the settled document, may be <code>null</code>
	 * @param amountApplied the share of this payment applied to it, not <code>null</code>
	 */
	public record Allocation(String documentNumber, LocalDate documentDate, BigDecimal documentTotal,
			BigDecimal amountApplied) implements Serializable {

		public Allocation {
			Objects.requireNonNull(amountApplied, "Applied amount must not be null");
			if (documentNumber == null || documentNumber.isBlank()) {
				throw new IllegalArgumentException("Allocated document number must not be null or blank");
			}
		}
	}

	/**
	 * Gets the total allocated across the settled documents, which equals {@link #amountPaid()}
	 * for a fully allocated receipt.
	 * @return the allocated amount, never <code>null</code>
	 */
	public BigDecimal allocatedAmount() {
		return allocations.stream().map(Allocation::amountApplied).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the part of the payment not applied to any document, i.e. money held on account.
	 * @return the unapplied amount, never <code>null</code>
	 */
	public BigDecimal unappliedAmount() {
		if (allocations.isEmpty()) {
			return BigDecimal.ZERO.setScale(MONETARY_SCALE);
		}
		return amountPaid.subtract(allocatedAmount()).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets whether the receipt leaves nothing owed.
	 * @return <code>true</code> when the remaining balance is zero or unset
	 */
	public boolean isSettledInFull() {
		return balanceRemaining == null || balanceRemaining.signum() <= 0;
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");

		DocumentView.Builder view = DocumentView.titled("PAYMENT RECEIPT").reference(number)
				.meta("Payment date", context.date(paymentDate)).meta("Method", method.label());
		if (transactionReference != null && !transactionReference.isBlank()) {
			view.meta("Transaction ref", transactionReference);
		}
		view.party(payer.asBlock("RECEIVED FROM"));

		view.table(
				List.of(DocumentView.Column.text("Document", 3f), DocumentView.Column.text("Dated", 2f),
						DocumentView.Column.amount("Document total", 2.4f),
						DocumentView.Column.amount("Applied", 2.4f)),
				rows(context));

		if (!allocations.isEmpty()) {
			view.total("Allocated", context.money(allocatedAmount()));
			if (unappliedAmount().signum() != 0) {
				view.total("Held on account", context.money(unappliedAmount()));
			}
		}
		view.grandTotal("AMOUNT RECEIVED", context.money(amountPaid));
		if (balanceRemaining != null) {
			view.total("Balance remaining", context.money(balanceRemaining));
		}

		notes.forEach(view::note);
		view.note(isSettledInFull() ? "Received with thanks. This receipt settles the above in full."
				: "Received with thanks. A balance remains outstanding on the above.");
		return view.build();
	}

	private List<DocumentView.Row> rows(DocumentContext context) {
		if (allocations.isEmpty()) {
			return List.of(DocumentView.Row.of("Payment received on account", context.date(paymentDate),
					context.money(null), context.money(amountPaid)));
		}
		List<DocumentView.Row> rows = new ArrayList<>(allocations.size());
		for (Allocation allocation : allocations) {
			rows.add(DocumentView.Row.of(allocation.documentNumber(), context.date(allocation.documentDate()),
					context.money(allocation.documentTotal()), context.money(allocation.amountApplied())));
		}
		return rows;
	}

	/**
	 * Starts building a receipt.
	 * @param number the receipt number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder number(String number) {
		return new Builder(number);
	}

	/**
	 * Fluent builder for {@link Receipt}.
	 */
	public static final class Builder {

		private final String number;
		private final List<Allocation> allocations = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();

		private LocalDate paymentDate = LocalDate.now();
		private Party payer;
		private BigDecimal amountPaid;
		private PaymentMethod method = PaymentMethod.OTHER;
		private String transactionReference;
		private BigDecimal balanceRemaining;
		private String currency = DEFAULT_CURRENCY;

		private Builder(String number) {
			this.number = number;
		}

		/**
		 * Sets the date the money was received, defaulting to today.
		 * @param paymentDate the date, not <code>null</code>
		 * @return this builder
		 */
		public Builder on(LocalDate paymentDate) {
			this.paymentDate = paymentDate;
			return this;
		}

		/**
		 * Sets the paying party.
		 * @param payer the party, not <code>null</code>
		 * @return this builder
		 */
		public Builder from(Party payer) {
			this.payer = payer;
			return this;
		}

		/**
		 * Sets the paying party from a name and an inline address.
		 * @param name the party name, not <code>null</code> and not blank
		 * @param addressLines the address lines
		 * @return this builder
		 */
		public Builder from(String name, String... addressLines) {
			return from(Party.of(name, addressLines));
		}

		/**
		 * Sets the amount received and how it arrived.
		 * @param amountPaid the amount, not <code>null</code> and not negative
		 * @param method the payment method, not <code>null</code>
		 * @return this builder
		 */
		public Builder paid(BigDecimal amountPaid, PaymentMethod method) {
			this.amountPaid = amountPaid;
			this.method = method;
			return this;
		}

		/**
		 * Sets the amount received, leaving the method unspecified.
		 * @param amountPaid the amount, not <code>null</code> and not negative
		 * @return this builder
		 */
		public Builder paid(BigDecimal amountPaid) {
			this.amountPaid = amountPaid;
			return this;
		}

		/**
		 * Sets the bank or gateway reference.
		 * @param transactionReference the reference, may be <code>null</code>
		 * @return this builder
		 */
		public Builder transactionReference(String transactionReference) {
			this.transactionReference = transactionReference;
			return this;
		}

		/**
		 * Applies part of this payment to an open document.
		 * @param allocation the allocation, not <code>null</code>
		 * @return this builder
		 */
		public Builder against(Allocation allocation) {
			this.allocations.add(Objects.requireNonNull(allocation, "Allocation must not be null"));
			return this;
		}

		/**
		 * Applies part of this payment to an open document.
		 * @param documentNumber the settled document number, not <code>null</code> and not blank
		 * @param documentDate the settled document date, may be <code>null</code>
		 * @param documentTotal the full amount of that document, may be <code>null</code>
		 * @param amountApplied the share applied to it, not <code>null</code>
		 * @return this builder
		 */
		public Builder against(String documentNumber, LocalDate documentDate, BigDecimal documentTotal,
				BigDecimal amountApplied) {
			return against(new Allocation(documentNumber, documentDate, documentTotal, amountApplied));
		}

		/**
		 * Applies this payment in full to one open document.
		 * @param documentNumber the settled document number, not <code>null</code> and not blank
		 * @param amountApplied the amount applied, not <code>null</code>
		 * @return this builder
		 */
		public Builder against(String documentNumber, BigDecimal amountApplied) {
			return against(new Allocation(documentNumber, null, amountApplied, amountApplied));
		}

		/**
		 * Sets the balance still owed after this payment.
		 * @param balanceRemaining the balance, may be <code>null</code> when not tracked
		 * @return this builder
		 */
		public Builder balanceRemaining(BigDecimal balanceRemaining) {
			this.balanceRemaining = balanceRemaining;
			return this;
		}

		/**
		 * Sets the ISO 4217 currency code.
		 * @param currency the currency code, may be <code>null</code> for the default
		 * @return this builder
		 */
		public Builder currency(String currency) {
			this.currency = currency;
			return this;
		}

		/**
		 * Adds a closing prose line, ignoring a blank one.
		 * @param note the note, may be <code>null</code> or blank
		 * @return this builder
		 */
		public Builder note(String note) {
			if (note != null && !note.isBlank()) {
				this.notes.add(note);
			}
			return this;
		}

		/**
		 * Builds the receipt.
		 * @return a new immutable {@link Receipt}
		 */
		public Receipt build() {
			return new Receipt(number, paymentDate, payer, amountPaid, method, transactionReference, allocations,
					balanceRemaining, currency, notes);
		}
	}
}
