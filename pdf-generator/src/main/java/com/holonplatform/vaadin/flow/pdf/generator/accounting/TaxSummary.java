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
 * Tax collected over a period, broken down by rate — the working behind a VAT or GST return.
 *
 * <p>
 * Only the taxable base and the rate are supplied; the tax and gross figures are derived, so the
 * report cannot disagree with itself:
 *
 * <pre>
 * TaxSummary summary = TaxSummary.period(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31))
 *         .registration("IE1234567AB")
 *         .bucketPercent("Standard rate supplies", 23, new BigDecimal("48200.00"))
 *         .bucketPercent("Reduced rate supplies", 13.5, new BigDecimal("6400.00"))
 *         .bucketPercent("Zero rated exports", 0, new BigDecimal("12000.00"))
 *         .build();
 * </pre>
 *
 * @param periodStart the first day covered, not <code>null</code>
 * @param periodEnd the last day covered, not <code>null</code>
 * @param buckets the rate bands, not <code>null</code> and not empty
 * @param registration the tax registration number, may be <code>null</code>
 * @param entity the registered business, may be <code>null</code>
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param heading the report heading, not <code>null</code> and not blank
 * @param notes closing prose lines, not <code>null</code>
 *
 * @since 12.0.1
 */
public record TaxSummary(LocalDate periodStart, LocalDate periodEnd, List<TaxBucket> buckets, String registration,
		Party entity, String currency, String heading, List<String> notes) implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = 2;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	/** Heading applied when the caller does not pick one. */
	public static final String DEFAULT_HEADING = "TAX SUMMARY";

	public TaxSummary {
		Objects.requireNonNull(periodStart, "Period start must not be null");
		Objects.requireNonNull(periodEnd, "Period end must not be null");
		if (periodEnd.isBefore(periodStart)) {
			throw new IllegalArgumentException("Period end " + periodEnd + " precedes period start " + periodStart);
		}
		if (buckets == null || buckets.isEmpty()) {
			throw new IllegalArgumentException("A tax summary must carry at least one rate band");
		}
		buckets = List.copyOf(buckets);
		notes = (notes == null) ? List.of() : List.copyOf(notes);
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
		heading = (heading == null || heading.isBlank()) ? DEFAULT_HEADING : heading;
	}

	/**
	 * One rate band and the turnover that fell into it.
	 *
	 * @param label what the band covers, not <code>null</code> and not blank
	 * @param rate the tax rate as a fraction, e.g. {@code 0.23} for 23%, not <code>null</code>
	 * @param taxableAmount the net turnover taxed at that rate, not <code>null</code>
	 */
	public record TaxBucket(String label, BigDecimal rate, BigDecimal taxableAmount) implements Serializable {

		public TaxBucket {
			Objects.requireNonNull(taxableAmount, "Taxable amount must not be null");
			if (label == null || label.isBlank()) {
				throw new IllegalArgumentException("Tax band label must not be null or blank");
			}
			rate = (rate == null) ? BigDecimal.ZERO : rate;
			if (rate.signum() < 0) {
				throw new IllegalArgumentException("Tax rate must not be negative, was " + rate);
			}
		}

		/**
		 * Gets the tax charged on this band.
		 * @return the tax amount, never <code>null</code>
		 */
		public BigDecimal taxAmount() {
			return taxableAmount.multiply(rate).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
		}

		/**
		 * Gets the gross turnover for this band, i.e. taxable plus tax.
		 * @return the gross amount, never <code>null</code>
		 */
		public BigDecimal grossAmount() {
			return taxableAmount.add(taxAmount()).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
		}

		/**
		 * Gets the rate as a printed percentage, e.g. {@code "13.5%"}.
		 * @return the formatted rate, never <code>null</code>
		 */
		public String formattedRate() {
			BigDecimal percent = rate.multiply(BigDecimal.valueOf(100)).stripTrailingZeros();
			return ((percent.scale() <= 0) ? percent.toBigInteger().toString() : percent.toPlainString()) + "%";
		}
	}

	/**
	 * Gets the total net turnover across all bands.
	 * @return the taxable total, never <code>null</code>
	 */
	public BigDecimal totalTaxable() {
		return buckets.stream().map(TaxBucket::taxableAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the total tax across all bands.
	 * @return the tax total, never <code>null</code>
	 */
	public BigDecimal totalTax() {
		return buckets.stream().map(TaxBucket::taxAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the total gross turnover across all bands.
	 * @return the gross total, never <code>null</code>
	 */
	public BigDecimal totalGross() {
		return totalTaxable().add(totalTax());
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");

		DocumentView.Builder view = DocumentView.titled(heading)
				.reference(context.date(periodStart) + " \u2013 " + context.date(periodEnd))
				.meta("Period from", context.date(periodStart)).meta("Period to", context.date(periodEnd))
				.meta("Registration", registration);
		if (entity != null) {
			view.party(entity.asBlock("REGISTERED ENTITY"));
		}

		List<DocumentView.Row> rows = new ArrayList<>(buckets.size());
		for (TaxBucket bucket : buckets) {
			rows.add(DocumentView.Row.of(bucket.formattedRate(), bucket.label(), context.money(bucket.taxableAmount()),
					context.money(bucket.taxAmount()), context.money(bucket.grossAmount())));
		}
		view.table(List.of(DocumentView.Column.text("Rate", 1.4f), DocumentView.Column.text("Band", 4.2f),
				DocumentView.Column.amount("Taxable", 2.2f), DocumentView.Column.amount("Tax", 2f),
				DocumentView.Column.amount("Gross", 2.2f)), rows);

		view.total("Total taxable", context.money(totalTaxable()));
		view.total("Total gross", context.money(totalGross()));
		view.grandTotal("TAX PAYABLE", context.money(totalTax()));

		notes.forEach(view::note);
		return view.build();
	}

	/**
	 * Starts building a tax summary.
	 * @param periodStart the first day covered, not <code>null</code>
	 * @param periodEnd the last day covered, not <code>null</code>
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder period(LocalDate periodStart, LocalDate periodEnd) {
		return new Builder(periodStart, periodEnd);
	}

	/**
	 * Fluent builder for {@link TaxSummary}.
	 */
	public static final class Builder {

		private final LocalDate periodStart;
		private final LocalDate periodEnd;
		private final List<TaxBucket> buckets = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();

		private String registration;
		private Party entity;
		private String currency = DEFAULT_CURRENCY;
		private String heading = DEFAULT_HEADING;

		private Builder(LocalDate periodStart, LocalDate periodEnd) {
			this.periodStart = periodStart;
			this.periodEnd = periodEnd;
		}

		/**
		 * Adds a rate band.
		 * @param bucket the band, not <code>null</code>
		 * @return this builder
		 */
		public Builder bucket(TaxBucket bucket) {
			this.buckets.add(Objects.requireNonNull(bucket, "Tax band must not be null"));
			return this;
		}

		/**
		 * Adds a rate band with the rate given as a fraction, e.g. {@code 0.23} for 23%.
		 * @param label what the band covers, not <code>null</code> and not blank
		 * @param rate the rate as a fraction, may be <code>null</code> for zero
		 * @param taxableAmount the net turnover, not <code>null</code>
		 * @return this builder
		 */
		public Builder bucket(String label, BigDecimal rate, BigDecimal taxableAmount) {
			return bucket(new TaxBucket(label, rate, taxableAmount));
		}

		/**
		 * Adds a rate band with the rate given as a percentage, e.g. {@code 13.5} for 13.5%.
		 * @param label what the band covers, not <code>null</code> and not blank
		 * @param percent the rate as a percentage, must not be negative
		 * @param taxableAmount the net turnover, not <code>null</code>
		 * @return this builder
		 */
		public Builder bucketPercent(String label, double percent, BigDecimal taxableAmount) {
			return bucket(label, BigDecimal.valueOf(percent).divide(BigDecimal.valueOf(100)), taxableAmount);
		}

		/**
		 * Sets the tax registration number.
		 * @param registration the registration number, may be <code>null</code>
		 * @return this builder
		 */
		public Builder registration(String registration) {
			this.registration = registration;
			return this;
		}

		/**
		 * Sets the registered business, printed as an address block.
		 * @param entity the party, may be <code>null</code>
		 * @return this builder
		 */
		public Builder entity(Party entity) {
			this.entity = entity;
			return this;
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
		 * Builds the tax summary.
		 * @return a new immutable {@link TaxSummary}
		 */
		public TaxSummary build() {
			return new TaxSummary(periodStart, periodEnd, buckets, registration, entity, currency, heading, notes);
		}
	}
}
