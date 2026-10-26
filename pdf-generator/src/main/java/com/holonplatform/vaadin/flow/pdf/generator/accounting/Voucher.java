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

import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;

/**
 * A double-entry voucher: the posting slip that records a transaction in the general ledger.
 *
 * <p>
 * A voucher that does not balance is an error, not a document, so {@link #build()} refuses to
 * produce one:
 *
 * <pre>
 * Voucher voucher = Voucher.number("JV-2026-0087", VoucherType.JOURNAL)
 *         .on(LocalDate.of(2026, 3, 31))
 *         .narration("Accrual of March consulting revenue")
 *         .debit("1200", "Accounts receivable", new BigDecimal("2000.00"))
 *         .credit("4000", "Consulting revenue", new BigDecimal("2000.00"))
 *         .approval("Prepared by")
 *         .approval("Approved by")
 *         .build();
 * </pre>
 *
 * @param number the voucher number, not <code>null</code> and not blank
 * @param type what kind of voucher this is, not <code>null</code>
 * @param date the posting date, not <code>null</code>
 * @param narration the explanation of the transaction, may be <code>null</code>
 * @param entries the ledger postings, not <code>null</code> and not empty
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param approvals the signature captions printed at the foot, not <code>null</code>
 * @param notes closing prose lines, not <code>null</code>
 *
 * @since 12.0.1
 */
public record Voucher(String number, VoucherType type, LocalDate date, String narration, List<Entry> entries,
		String currency, List<String> approvals, List<String> notes) implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	public Voucher {
		Objects.requireNonNull(type, "Voucher type must not be null");
		Objects.requireNonNull(date, "Voucher date must not be null");
		if (number == null || number.isBlank()) {
			throw new IllegalArgumentException("Voucher number must not be null or blank");
		}
		if (entries == null || entries.isEmpty()) {
			throw new IllegalArgumentException("A voucher must carry at least one posting");
		}
		entries = List.copyOf(entries);
		approvals = (approvals == null) ? List.of() : List.copyOf(approvals);
		notes = (notes == null) ? List.of() : List.copyOf(notes);
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
	}

	/**
	 * One side of a double-entry posting.
	 *
	 * @param accountCode the chart-of-accounts code, not <code>null</code> and not blank
	 * @param accountName the account name, not <code>null</code>
	 * @param debit the debit amount, may be <code>null</code>
	 * @param credit the credit amount, may be <code>null</code>
	 */
	public record Entry(String accountCode, String accountName, BigDecimal debit, BigDecimal credit)
			implements Serializable {

		public Entry {
			Objects.requireNonNull(accountName, "Account name must not be null");
			if (accountCode == null || accountCode.isBlank()) {
				throw new IllegalArgumentException("Account code must not be null or blank");
			}
			if (debit != null && credit != null) {
				throw new IllegalArgumentException(
						"A voucher posting is either a debit or a credit, not both: " + accountCode);
			}
			if (debit == null && credit == null) {
				throw new IllegalArgumentException(
						"A voucher posting must carry either a debit or a credit: " + accountCode);
			}
		}
	}

	/**
	 * Gets the sum of the debit postings.
	 * @return the total debits, never <code>null</code>
	 */
	public BigDecimal totalDebits() {
		return sum(true);
	}

	/**
	 * Gets the sum of the credit postings.
	 * @return the total credits, never <code>null</code>
	 */
	public BigDecimal totalCredits() {
		return sum(false);
	}

	/**
	 * Gets whether debits equal credits, as double-entry bookkeeping requires.
	 * @return <code>true</code> when the voucher balances
	 */
	public boolean isBalanced() {
		return totalDebits().compareTo(totalCredits()) == 0;
	}

	private BigDecimal sum(boolean debits) {
		return entries.stream().map(entry -> debits ? entry.debit() : entry.credit()).filter(Objects::nonNull)
				.reduce(BigDecimal.ZERO, BigDecimal::add).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");

		DocumentView.Builder view = DocumentView.titled(type.title()).reference(number)
				.meta("Posting date", context.date(date)).meta("Voucher type", type.label());
		if (narration != null && !narration.isBlank()) {
			view.meta("Narration", narration);
		}

		List<DocumentView.Row> rows = new ArrayList<>(entries.size());
		for (Entry entry : entries) {
			rows.add(DocumentView.Row.of(entry.accountCode(), entry.accountName(),
					(entry.debit() == null) ? "" : context.money(entry.debit()),
					(entry.credit() == null) ? "" : context.money(entry.credit())));
		}
		view.table(List.of(DocumentView.Column.text("Account code", 2f), DocumentView.Column.text("Account", 5f),
				DocumentView.Column.amount("Debit", 2.2f), DocumentView.Column.amount("Credit", 2.2f)), rows, false);

		view.total("Total debits", context.money(totalDebits()));
		view.total("Total credits", context.money(totalCredits()));
		view.grandTotal(isBalanced() ? "BALANCED" : "OUT OF BALANCE",
				context.money(totalDebits().subtract(totalCredits()).abs()));

		notes.forEach(view::note);
		for (String approval : approvals) {
			view.note(approval + ":  ______________________________");
		}
		return view.build();
	}

	/**
	 * Starts building a voucher.
	 * @param number the voucher number, not <code>null</code> and not blank
	 * @param type what kind of voucher this is, not <code>null</code>
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder number(String number, VoucherType type) {
		return new Builder(number, type);
	}

	/**
	 * Fluent builder for {@link Voucher}.
	 */
	public static final class Builder {

		private final String number;
		private final VoucherType type;
		private final List<Entry> entries = new ArrayList<>();
		private final List<String> approvals = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();

		private LocalDate date = LocalDate.now();
		private String narration;
		private String currency = DEFAULT_CURRENCY;

		private Builder(String number, VoucherType type) {
			this.number = number;
			this.type = Objects.requireNonNull(type, "Voucher type must not be null");
		}

		/**
		 * Sets the posting date, defaulting to today.
		 * @param date the date, not <code>null</code>
		 * @return this builder
		 */
		public Builder on(LocalDate date) {
			this.date = date;
			return this;
		}

		/**
		 * Sets the explanation of the transaction.
		 * @param narration the narration, may be <code>null</code>
		 * @return this builder
		 */
		public Builder narration(String narration) {
			this.narration = narration;
			return this;
		}

		/**
		 * Adds a debit posting.
		 * @param accountCode the account code, not <code>null</code> and not blank
		 * @param accountName the account name, not <code>null</code>
		 * @param amount the amount, not <code>null</code>
		 * @return this builder
		 */
		public Builder debit(String accountCode, String accountName, BigDecimal amount) {
			this.entries.add(new Entry(accountCode, accountName, Objects.requireNonNull(amount), null));
			return this;
		}

		/**
		 * Adds a credit posting.
		 * @param accountCode the account code, not <code>null</code> and not blank
		 * @param accountName the account name, not <code>null</code>
		 * @param amount the amount, not <code>null</code>
		 * @return this builder
		 */
		public Builder credit(String accountCode, String accountName, BigDecimal amount) {
			this.entries.add(new Entry(accountCode, accountName, null, Objects.requireNonNull(amount)));
			return this;
		}

		/**
		 * Adds a signature caption printed at the foot of the voucher.
		 * @param caption the caption, e.g. {@code "Approved by"}, may be <code>null</code> or blank
		 * @return this builder
		 */
		public Builder approval(String caption) {
			if (caption != null && !caption.isBlank()) {
				this.approvals.add(caption);
			}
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
		 * Builds the voucher, refusing to produce one whose debits do not equal its credits.
		 * @return a new immutable {@link Voucher}
		 * @throws IllegalStateException if the postings do not balance
		 */
		public Voucher build() {
			Voucher voucher = new Voucher(number, type, date, narration, entries, currency, approvals, notes);
			if (!voucher.isBalanced()) {
				throw new IllegalStateException("Voucher " + number + " does not balance: debits "
						+ voucher.totalDebits() + " against credits " + voucher.totalCredits());
			}
			return voucher;
		}

		/**
		 * Builds the voucher without enforcing the double-entry rule, for the rare case of
		 * printing a draft that is still being corrected.
		 * @return a new immutable {@link Voucher}, possibly unbalanced
		 */
		public Voucher buildUnbalanced() {
			return new Voucher(number, type, date, narration, entries, currency, approvals, notes);
		}
	}
}
