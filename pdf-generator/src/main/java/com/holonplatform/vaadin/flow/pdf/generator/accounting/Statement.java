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
import com.holonplatform.vaadin.flow.pdf.generator.document.PaymentInfo;
import com.holonplatform.vaadin.flow.pdf.generator.document.PaymentQr;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;

/**
 * A statement of account: everything that moved on one customer's ledger over a period, with a
 * running balance and an optional ageing analysis.
 *
 * <p>
 * The running balance is computed here rather than supplied, so a caller only lists what happened:
 *
 * <pre>
 * Statement statement = Statement.number("STM-2026-03")
 *         .forCustomer(Party.of("Acme Ltd", "12 Harbour Road", "Dublin 2"))
 *         .period(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))
 *         .openingBalance(new BigDecimal("1200.00"))
 *         .charge(LocalDate.of(2026, 3, 4), "INV-2026-0042", "March consulting", new BigDecimal("2000.00"))
 *         .credit(LocalDate.of(2026, 3, 18), "RCP-2026-0113", "Payment received", new BigDecimal("1845.00"))
 *         .ageing("Current", new BigDecimal("2000.00"))
 *         .ageing("31-60 days", new BigDecimal("155.00"))
 *         .build();
 * </pre>
 *
 * @param number the statement reference, not <code>null</code> and not blank
 * @param customer the party the ledger belongs to, not <code>null</code>
 * @param periodStart the first day covered, may be <code>null</code>
 * @param periodEnd the last day covered, may be <code>null</code>
 * @param openingBalance the balance carried into the period, not <code>null</code>
 * @param entries the movements, oldest first, not <code>null</code>
 * @param ageing the ageing buckets, not <code>null</code>, possibly empty
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param payment optional payment instructions for the closing balance, may be <code>null</code>
 * @param notes closing prose lines, not <code>null</code>
 *
 * @since 12.0.1
 */
public record Statement(String number, Party customer, LocalDate periodStart, LocalDate periodEnd,
		BigDecimal openingBalance, List<Entry> entries, List<AgeingBucket> ageing, String currency,
		PaymentInfo payment, List<String> notes) implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	public Statement {
		Objects.requireNonNull(customer, "Statement customer must not be null");
		if (number == null || number.isBlank()) {
			throw new IllegalArgumentException("Statement number must not be null or blank");
		}
		openingBalance = (openingBalance == null) ? BigDecimal.ZERO : openingBalance;
		entries = (entries == null) ? List.of() : List.copyOf(entries);
		ageing = (ageing == null) ? List.of() : List.copyOf(ageing);
		notes = (notes == null) ? List.of() : List.copyOf(notes);
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
	}

	/**
	 * One movement on the ledger. A movement either charges the customer or credits them, never
	 * both.
	 *
	 * @param date the posting date, not <code>null</code>
	 * @param reference the source document number, may be <code>null</code>
	 * @param description what happened, not <code>null</code>
	 * @param charge the amount added to the balance, may be <code>null</code>
	 * @param credit the amount taken off the balance, may be <code>null</code>
	 */
	public record Entry(LocalDate date, String reference, String description, BigDecimal charge, BigDecimal credit)
			implements Serializable {

		public Entry {
			Objects.requireNonNull(date, "Entry date must not be null");
			Objects.requireNonNull(description, "Entry description must not be null");
			if (charge != null && credit != null) {
				throw new IllegalArgumentException(
						"A statement entry is either a charge or a credit, not both: " + description);
			}
			if (charge == null && credit == null) {
				throw new IllegalArgumentException(
						"A statement entry must carry either a charge or a credit: " + description);
			}
		}

		/**
		 * Gets the signed effect of this entry on the balance.
		 * @return the movement, positive for a charge and negative for a credit
		 */
		public BigDecimal movement() {
			return (charge != null) ? charge : credit.negate();
		}
	}

	/**
	 * One ageing bucket, e.g. {@code "31-60 days"}.
	 *
	 * @param label the bucket caption, not <code>null</code> and not blank
	 * @param amount the amount falling in the bucket, not <code>null</code>
	 */
	public record AgeingBucket(String label, BigDecimal amount) implements Serializable {

		public AgeingBucket {
			Objects.requireNonNull(amount, "Ageing bucket amount must not be null");
			if (label == null || label.isBlank()) {
				throw new IllegalArgumentException("Ageing bucket label must not be null or blank");
			}
		}
	}

	/**
	 * Gets the total charged over the period.
	 * @return the charges, never <code>null</code>
	 */
	public BigDecimal totalCharges() {
		return entries.stream().map(Entry::charge).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the total credited over the period.
	 * @return the credits, never <code>null</code>
	 */
	public BigDecimal totalCredits() {
		return entries.stream().map(Entry::credit).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the balance carried out of the period, i.e. opening plus charges less credits.
	 * @return the closing balance, never <code>null</code>
	 */
	public BigDecimal closingBalance() {
		return openingBalance.add(totalCharges()).subtract(totalCredits()).setScale(MONETARY_SCALE,
				RoundingMode.HALF_UP);
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");

		DocumentView.Builder view = DocumentView.titled("STATEMENT OF ACCOUNT").reference(number)
				.meta("Period from", context.date(periodStart)).meta("Period to", context.date(periodEnd))
				.party(customer.asBlock("ACCOUNT"));

		view.table(List.of(DocumentView.Column.text("Date", 1.8f), DocumentView.Column.text("Reference", 2.2f),
				DocumentView.Column.text("Description", 3.6f), DocumentView.Column.amount("Charges", 1.8f),
				DocumentView.Column.amount("Credits", 1.8f), DocumentView.Column.amount("Balance", 2f)), rows(context));

		view.total("Charges", context.money(totalCharges()));
		view.total("Credits", context.money(totalCredits()));
		for (AgeingBucket bucket : ageing) {
			view.total("Ageing \u00b7 " + bucket.label(), context.money(bucket.amount()));
		}
		view.grandTotal("BALANCE DUE", context.money(closingBalance()));

		view.qr(PaymentQr.resolve(context, payment, closingBalance(), number));
		notes.forEach(view::note);
		return view.build();
	}

	private List<DocumentView.Row> rows(DocumentContext context) {
		List<DocumentView.Row> rows = new ArrayList<>(entries.size() + 2);
		BigDecimal running = openingBalance.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
		rows.add(DocumentView.Row.emphasised(context.date(periodStart), "", "Balance brought forward", "", "",
				context.money(running)));
		for (Entry entry : entries) {
			running = running.add(entry.movement()).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
			rows.add(DocumentView.Row.of(context.date(entry.date()), orEmpty(entry.reference()), entry.description(),
					(entry.charge() == null) ? "" : context.money(entry.charge()),
					(entry.credit() == null) ? "" : context.money(entry.credit()), context.money(running)));
		}
		rows.add(DocumentView.Row.emphasised(context.date(periodEnd), "", "Balance carried forward", "", "",
				context.money(running)));
		return rows;
	}

	private static String orEmpty(String value) {
		return (value == null) ? "" : value;
	}

	/**
	 * Starts building a statement.
	 * @param number the statement reference, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder number(String number) {
		return new Builder(number);
	}

	/**
	 * Fluent builder for {@link Statement}.
	 */
	public static final class Builder {

		private final String number;
		private final List<Entry> entries = new ArrayList<>();
		private final List<AgeingBucket> ageing = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();

		private Party customer;
		private LocalDate periodStart;
		private LocalDate periodEnd;
		private BigDecimal openingBalance = BigDecimal.ZERO;
		private String currency = DEFAULT_CURRENCY;
		private PaymentInfo payment;

		private Builder(String number) {
			this.number = number;
		}

		/**
		 * Sets the party the ledger belongs to.
		 * @param customer the party, not <code>null</code>
		 * @return this builder
		 */
		public Builder forCustomer(Party customer) {
			this.customer = customer;
			return this;
		}

		/**
		 * Sets the party from a name and an inline address.
		 * @param name the party name, not <code>null</code> and not blank
		 * @param addressLines the address lines
		 * @return this builder
		 */
		public Builder forCustomer(String name, String... addressLines) {
			return forCustomer(Party.of(name, addressLines));
		}

		/**
		 * Sets the period covered.
		 * @param periodStart the first day, may be <code>null</code>
		 * @param periodEnd the last day, may be <code>null</code>
		 * @return this builder
		 */
		public Builder period(LocalDate periodStart, LocalDate periodEnd) {
			this.periodStart = periodStart;
			this.periodEnd = periodEnd;
			return this;
		}

		/**
		 * Sets the balance carried into the period.
		 * @param openingBalance the balance, may be <code>null</code> for zero
		 * @return this builder
		 */
		public Builder openingBalance(BigDecimal openingBalance) {
			this.openingBalance = openingBalance;
			return this;
		}

		/**
		 * Adds a movement.
		 * @param entry the movement, not <code>null</code>
		 * @return this builder
		 */
		public Builder entry(Entry entry) {
			this.entries.add(Objects.requireNonNull(entry, "Statement entry must not be null"));
			return this;
		}

		/**
		 * Adds a charge, i.e. something that increased what the customer owes.
		 * @param date the posting date, not <code>null</code>
		 * @param reference the source document number, may be <code>null</code>
		 * @param description what happened, not <code>null</code>
		 * @param amount the amount, not <code>null</code>
		 * @return this builder
		 */
		public Builder charge(LocalDate date, String reference, String description, BigDecimal amount) {
			return entry(new Entry(date, reference, description, amount, null));
		}

		/**
		 * Adds a credit, i.e. something that reduced what the customer owes.
		 * @param date the posting date, not <code>null</code>
		 * @param reference the source document number, may be <code>null</code>
		 * @param description what happened, not <code>null</code>
		 * @param amount the amount, not <code>null</code>
		 * @return this builder
		 */
		public Builder credit(LocalDate date, String reference, String description, BigDecimal amount) {
			return entry(new Entry(date, reference, description, null, amount));
		}

		/**
		 * Adds an ageing bucket.
		 * @param label the bucket caption, not <code>null</code> and not blank
		 * @param amount the amount in the bucket, not <code>null</code>
		 * @return this builder
		 */
		public Builder ageing(String label, BigDecimal amount) {
			this.ageing.add(new AgeingBucket(label, amount));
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
		 * Sets payment instructions for the closing balance.
		 * @param payment the payment information, may be <code>null</code>
		 * @return this builder
		 */
		public Builder payment(PaymentInfo payment) {
			this.payment = payment;
			return this;
		}

		/**
		 * Asks for settlement by UPI.
		 * @param vpa the virtual payment address, not <code>null</code>
		 * @param payeeName the payee name, not <code>null</code>
		 * @return this builder
		 */
		public Builder payUpi(String vpa, String payeeName) {
			return payment(PaymentInfo.upi(vpa, payeeName));
		}

		/**
		 * Asks for settlement by SEPA credit transfer.
		 * @param iban the beneficiary IBAN, not <code>null</code>
		 * @param beneficiaryName the beneficiary name, not <code>null</code>
		 * @return this builder
		 */
		public Builder paySepa(String iban, String beneficiaryName) {
			return payment(PaymentInfo.sepa(iban, beneficiaryName));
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
		 * Builds the statement.
		 * @return a new immutable {@link Statement}
		 */
		public Statement build() {
			return new Statement(number, customer, periodStart, periodEnd, openingBalance, entries, ageing, currency,
					payment, notes);
		}
	}
}
