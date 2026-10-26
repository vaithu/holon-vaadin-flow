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
 * The closing balance of every ledger account at a point in time, proving that the books balance.
 *
 * <pre>
 * TrialBalance trialBalance = TrialBalance.asAt(LocalDate.of(2026, 3, 31))
 *         .account("1000", "Cash at bank", new BigDecimal("18400.00"), null)
 *         .account("1200", "Accounts receivable", new BigDecimal("6200.00"), null)
 *         .account("4000", "Consulting revenue", null, new BigDecimal("24600.00"))
 *         .build();
 * </pre>
 *
 * @param asOf the date the balances are struck at, not <code>null</code>
 * @param accounts the ledger accounts, not <code>null</code> and not empty
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param heading the report heading, not <code>null</code> and not blank
 * @param notes closing prose lines, not <code>null</code>
 *
 * @since 12.0.1
 */
public record TrialBalance(LocalDate asOf, List<Account> accounts, String currency, String heading, List<String> notes)
		implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	/** Heading applied when the caller does not pick one. */
	public static final String DEFAULT_HEADING = "TRIAL BALANCE";

	public TrialBalance {
		Objects.requireNonNull(asOf, "Trial balance date must not be null");
		if (accounts == null || accounts.isEmpty()) {
			throw new IllegalArgumentException("A trial balance must carry at least one account");
		}
		accounts = List.copyOf(accounts);
		notes = (notes == null) ? List.of() : List.copyOf(notes);
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
		heading = (heading == null || heading.isBlank()) ? DEFAULT_HEADING : heading;
	}

	/**
	 * One ledger account and its closing balance. An account sits on one side only.
	 *
	 * @param code the chart-of-accounts code, not <code>null</code> and not blank
	 * @param name the account name, not <code>null</code>
	 * @param debit the debit balance, may be <code>null</code>
	 * @param credit the credit balance, may be <code>null</code>
	 */
	public record Account(String code, String name, BigDecimal debit, BigDecimal credit) implements Serializable {

		public Account {
			Objects.requireNonNull(name, "Account name must not be null");
			if (code == null || code.isBlank()) {
				throw new IllegalArgumentException("Account code must not be null or blank");
			}
			if (debit != null && credit != null) {
				throw new IllegalArgumentException(
						"An account carries either a debit or a credit balance, not both: " + code);
			}
		}
	}

	/**
	 * Gets the sum of the debit balances.
	 * @return the total debits, never <code>null</code>
	 */
	public BigDecimal totalDebits() {
		return sum(true);
	}

	/**
	 * Gets the sum of the credit balances.
	 * @return the total credits, never <code>null</code>
	 */
	public BigDecimal totalCredits() {
		return sum(false);
	}

	/**
	 * Gets the amount by which the two sides disagree, which must be zero in a healthy ledger.
	 * @return the difference, never <code>null</code>
	 */
	public BigDecimal difference() {
		return totalDebits().subtract(totalCredits()).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets whether debits equal credits.
	 * @return <code>true</code> when the ledger balances
	 */
	public boolean isBalanced() {
		return difference().signum() == 0;
	}

	private BigDecimal sum(boolean debits) {
		return accounts.stream().map(account -> debits ? account.debit() : account.credit()).filter(Objects::nonNull)
				.reduce(BigDecimal.ZERO, BigDecimal::add).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");

		DocumentView.Builder view = DocumentView.titled(heading).reference("As at " + context.date(asOf))
				.meta("Accounts", Integer.toString(accounts.size()))
				.meta("Debits", context.money(totalDebits())).meta("Credits", context.money(totalCredits()))
				.meta("Status", isBalanced() ? "Balanced" : "Out of balance");

		List<DocumentView.Row> rows = new ArrayList<>(accounts.size());
		for (Account account : accounts) {
			rows.add(DocumentView.Row.of(account.code(), account.name(),
					(account.debit() == null) ? "" : context.money(account.debit()),
					(account.credit() == null) ? "" : context.money(account.credit())));
		}
		view.table(List.of(DocumentView.Column.text("Code", 1.8f), DocumentView.Column.text("Account", 5.4f),
				DocumentView.Column.amount("Debit", 2.2f), DocumentView.Column.amount("Credit", 2.2f)), rows, false);

		view.total("Total debits", context.money(totalDebits()));
		view.total("Total credits", context.money(totalCredits()));
		if (isBalanced()) {
			view.grandTotal("BALANCED", context.money(totalDebits()));
		} else {
			view.grandTotal("DIFFERENCE", context.money(difference()));
		}

		notes.forEach(view::note);
		return view.build();
	}

	/**
	 * Starts building a trial balance.
	 * @param asOf the date the balances are struck at, not <code>null</code>
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder asAt(LocalDate asOf) {
		return new Builder(asOf);
	}

	/**
	 * Fluent builder for {@link TrialBalance}.
	 */
	public static final class Builder {

		private final LocalDate asOf;
		private final List<Account> accounts = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();

		private String currency = DEFAULT_CURRENCY;
		private String heading = DEFAULT_HEADING;

		private Builder(LocalDate asOf) {
			this.asOf = asOf;
		}

		/**
		 * Adds a ledger account.
		 * @param account the account, not <code>null</code>
		 * @return this builder
		 */
		public Builder account(Account account) {
			this.accounts.add(Objects.requireNonNull(account, "Account must not be null"));
			return this;
		}

		/**
		 * Adds a ledger account, passing <code>null</code> for the side it does not sit on.
		 * @param code the account code, not <code>null</code> and not blank
		 * @param name the account name, not <code>null</code>
		 * @param debit the debit balance, may be <code>null</code>
		 * @param credit the credit balance, may be <code>null</code>
		 * @return this builder
		 */
		public Builder account(String code, String name, BigDecimal debit, BigDecimal credit) {
			return account(new Account(code, name, debit, credit));
		}

		/**
		 * Adds an account carrying a debit balance.
		 * @param code the account code, not <code>null</code> and not blank
		 * @param name the account name, not <code>null</code>
		 * @param amount the debit balance, not <code>null</code>
		 * @return this builder
		 */
		public Builder debit(String code, String name, BigDecimal amount) {
			return account(new Account(code, name, Objects.requireNonNull(amount), null));
		}

		/**
		 * Adds an account carrying a credit balance.
		 * @param code the account code, not <code>null</code> and not blank
		 * @param name the account name, not <code>null</code>
		 * @param amount the credit balance, not <code>null</code>
		 * @return this builder
		 */
		public Builder credit(String code, String name, BigDecimal amount) {
			return account(new Account(code, name, null, Objects.requireNonNull(amount)));
		}

		/**
		 * Sets the report heading.
		 * @param heading the heading, may be <code>null</code> for the default
		 * @return this builder
		 */
		public Builder heading(String heading) {
			this.heading = heading;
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
		 * Builds the trial balance.
		 * @return a new immutable {@link TrialBalance}
		 */
		public TrialBalance build() {
			return new TrialBalance(asOf, accounts, currency, heading, notes);
		}
	}
}
