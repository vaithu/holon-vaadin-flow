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
import java.time.temporal.ChronoUnit;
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
 * A collections letter listing what is overdue and asking for it.
 *
 * <p>
 * The wording comes from the {@link DunningLevel} and the days overdue are computed from the due
 * dates, so a collections run only decides which documents and how firmly:
 *
 * <pre>
 * DunningLetter letter = DunningLetter.reference("DUN-2026-0007", DunningLevel.SECOND_NOTICE)
 *         .to(Party.of("Acme Ltd", "12 Harbour Road", "Dublin 2"))
 *         .on(LocalDate.of(2026, 4, 15))
 *         .overdue("INV-2026-0042", LocalDate.of(2026, 3, 30), new BigDecimal("2000.00"))
 *         .payBy(LocalDate.of(2026, 4, 30))
 *         .paySepa("IE29AIBK93115212345678", "Northwind Trading")
 *         .build();
 * </pre>
 *
 * @param reference the letter reference, not <code>null</code> and not blank
 * @param level how firmly the letter asks, not <code>null</code>
 * @param date the date of the letter, not <code>null</code>
 * @param customer the party being chased, not <code>null</code>
 * @param overdue the unpaid documents, not <code>null</code> and not empty
 * @param payBy the date by which settlement is expected, may be <code>null</code>
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param payment optional payment instructions, may be <code>null</code>
 * @param body the letter text, not <code>null</code>; when empty the level's own wording is used
 *
 * @since 12.0.1
 */
public record DunningLetter(String reference, DunningLevel level, LocalDate date, Party customer,
		List<OverdueDocument> overdue, LocalDate payBy, String currency, PaymentInfo payment, List<String> body)
		implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	public DunningLetter {
		Objects.requireNonNull(level, "Dunning level must not be null");
		Objects.requireNonNull(date, "Letter date must not be null");
		Objects.requireNonNull(customer, "Customer must not be null");
		if (reference == null || reference.isBlank()) {
			throw new IllegalArgumentException("Letter reference must not be null or blank");
		}
		if (overdue == null || overdue.isEmpty()) {
			throw new IllegalArgumentException("A dunning letter must list at least one overdue document");
		}
		overdue = List.copyOf(overdue);
		body = (body == null) ? List.of() : List.copyOf(body);
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
	}

	/**
	 * One unpaid document being chased.
	 *
	 * @param number the document number, not <code>null</code> and not blank
	 * @param dueDate the date it fell due, may be <code>null</code>
	 * @param amount the amount outstanding, not <code>null</code>
	 */
	public record OverdueDocument(String number, LocalDate dueDate, BigDecimal amount) implements Serializable {

		public OverdueDocument {
			Objects.requireNonNull(amount, "Overdue amount must not be null");
			if (number == null || number.isBlank()) {
				throw new IllegalArgumentException("Overdue document number must not be null or blank");
			}
		}

		/**
		 * Gets how many days this document has been overdue as at the given date.
		 * @param asOf the reference date, not <code>null</code>
		 * @return the days overdue, or {@code -1} when the due date is unknown
		 */
		public long daysOverdue(LocalDate asOf) {
			if (dueDate == null) {
				return -1;
			}
			return Math.max(0, ChronoUnit.DAYS.between(dueDate, Objects.requireNonNull(asOf)));
		}
	}

	/**
	 * Gets the total amount being chased.
	 * @return the outstanding total, never <code>null</code>
	 */
	public BigDecimal totalOverdue() {
		return overdue.stream().map(OverdueDocument::amount).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the age of the oldest unpaid document as at the letter date.
	 * @return the days overdue, or {@code 0} when no due date is known
	 */
	public long oldestDaysOverdue() {
		return overdue.stream().mapToLong(item -> item.daysOverdue(date)).filter(days -> days >= 0).max().orElse(0);
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");

		DocumentView.Builder view = DocumentView.titled(level.title()).reference(reference)
				.meta("Date", context.date(date)).meta("Stage", level.label())
				.meta("Settle by", context.date(payBy)).party(customer.asBlock("TO"));

		List<DocumentView.Row> rows = new ArrayList<>(overdue.size());
		for (OverdueDocument item : overdue) {
			long days = item.daysOverdue(date);
			rows.add(DocumentView.Row.of(item.number(), context.date(item.dueDate()),
					(days < 0) ? "\u2014" : Long.toString(days), context.money(item.amount())));
		}
		view.table(List.of(DocumentView.Column.text("Document", 3.4f), DocumentView.Column.text("Due date", 2.4f),
				DocumentView.Column.amount("Days overdue", 2.2f), DocumentView.Column.amount("Amount", 2.4f)), rows);

		view.grandTotal("TOTAL OVERDUE", context.money(totalOverdue()));
		view.qr(PaymentQr.resolve(context, payment, totalOverdue(), reference));

		if (body.isEmpty()) {
			view.note(level.body());
		} else {
			body.forEach(view::note);
		}
		if (payBy != null) {
			view.note("Please settle the above by " + context.date(payBy) + ".");
		}
		return view.build();
	}

	/**
	 * Starts building a dunning letter.
	 * @param reference the letter reference, not <code>null</code> and not blank
	 * @param level how firmly the letter asks, not <code>null</code>
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder reference(String reference, DunningLevel level) {
		return new Builder(reference, level);
	}

	/**
	 * Fluent builder for {@link DunningLetter}.
	 */
	public static final class Builder {

		private final String reference;
		private final DunningLevel level;
		private final List<OverdueDocument> overdue = new ArrayList<>();
		private final List<String> body = new ArrayList<>();

		private LocalDate date = LocalDate.now();
		private Party customer;
		private LocalDate payBy;
		private String currency = DEFAULT_CURRENCY;
		private PaymentInfo payment;

		private Builder(String reference, DunningLevel level) {
			this.reference = reference;
			this.level = Objects.requireNonNull(level, "Dunning level must not be null");
		}

		/**
		 * Sets the date of the letter, defaulting to today.
		 * @param date the date, not <code>null</code>
		 * @return this builder
		 */
		public Builder on(LocalDate date) {
			this.date = date;
			return this;
		}

		/**
		 * Sets the party being chased.
		 * @param customer the party, not <code>null</code>
		 * @return this builder
		 */
		public Builder to(Party customer) {
			this.customer = customer;
			return this;
		}

		/**
		 * Sets the party being chased from a name and an inline address.
		 * @param name the party name, not <code>null</code> and not blank
		 * @param addressLines the address lines
		 * @return this builder
		 */
		public Builder to(String name, String... addressLines) {
			return to(Party.of(name, addressLines));
		}

		/**
		 * Adds an unpaid document.
		 * @param document the document, not <code>null</code>
		 * @return this builder
		 */
		public Builder overdue(OverdueDocument document) {
			this.overdue.add(Objects.requireNonNull(document, "Overdue document must not be null"));
			return this;
		}

		/**
		 * Adds an unpaid document.
		 * @param number the document number, not <code>null</code> and not blank
		 * @param dueDate the date it fell due, may be <code>null</code>
		 * @param amount the amount outstanding, not <code>null</code>
		 * @return this builder
		 */
		public Builder overdue(String number, LocalDate dueDate, BigDecimal amount) {
			return overdue(new OverdueDocument(number, dueDate, amount));
		}

		/**
		 * Sets the date by which settlement is expected.
		 * @param payBy the date, may be <code>null</code>
		 * @return this builder
		 */
		public Builder payBy(LocalDate payBy) {
			this.payBy = payBy;
			return this;
		}

		/**
		 * Sets the date by which settlement is expected, counted from the letter date.
		 * @param days the number of days, must not be negative
		 * @return this builder
		 */
		public Builder payWithinDays(int days) {
			if (days < 0) {
				throw new IllegalArgumentException("Settlement window must not be negative, was " + days);
			}
			this.payBy = date.plusDays(days);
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
		 * Sets the payment instructions.
		 * @param payment the payment information, may be <code>null</code>
		 * @return this builder
		 */
		public Builder payment(PaymentInfo payment) {
			this.payment = payment;
			return this;
		}

		/**
		 * Asks for payment by UPI.
		 * @param vpa the virtual payment address, not <code>null</code>
		 * @param payeeName the payee name, not <code>null</code>
		 * @return this builder
		 */
		public Builder payUpi(String vpa, String payeeName) {
			return payment(PaymentInfo.upi(vpa, payeeName));
		}

		/**
		 * Asks for payment by SEPA credit transfer.
		 * @param iban the beneficiary IBAN, not <code>null</code>
		 * @param beneficiaryName the beneficiary name, not <code>null</code>
		 * @return this builder
		 */
		public Builder paySepa(String iban, String beneficiaryName) {
			return payment(PaymentInfo.sepa(iban, beneficiaryName));
		}

		/**
		 * Adds a line of letter text, replacing the level's default wording. A blank line is
		 * ignored.
		 * @param text the text, may be <code>null</code> or blank
		 * @return this builder
		 */
		public Builder body(String text) {
			if (text != null && !text.isBlank()) {
				this.body.add(text);
			}
			return this;
		}

		/**
		 * Builds the letter.
		 * @return a new immutable {@link DunningLetter}
		 */
		public DunningLetter build() {
			return new DunningLetter(reference, level, date, customer, overdue, payBy, currency, payment, body);
		}
	}
}
