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

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentView;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;

/**
 * Every commercial document that prices a list of lines: invoice, quotation, proforma, credit
 * note, debit note, delivery note and purchase order.
 *
 * <p>
 * These seven differ in wording and in sign, not in structure, so {@link DocumentKind} carries the
 * difference and one record covers them all:
 *
 * <pre>
 * BusinessDocument invoice = BusinessDocument.invoice("INV-2026-0042")
 *         .billTo(Party.of("Acme Ltd", "12 Harbour Road", "Dublin 2"))
 *         .item("Consulting", 12, new BigDecimal("150.00"))
 *         .taxPercent(23)
 *         .dueInDays(30)
 *         .payUpi("acme@okbank", "Acme Ltd")
 *         .build();
 *
 * byte[] pdf = Documents.&lt;BusinessDocument&gt;generator().generate(invoice);
 * </pre>
 *
 * @param kind what the document is, not <code>null</code>
 * @param number the document number, not <code>null</code> and not blank
 * @param issueDate the date of issue, not <code>null</code>
 * @param dueDate the due, validity or delivery date, may be <code>null</code>
 * @param billTo the party the document is addressed to, not <code>null</code>
 * @param shipTo the delivery party, may be <code>null</code>
 * @param items the priced lines, not <code>null</code> and not empty
 * @param taxRate the tax rate as a fraction, e.g. {@code 0.23} for 23%, not <code>null</code>
 * @param currency the ISO 4217 currency code, not <code>null</code>
 * @param payment optional payment instructions, may be <code>null</code>
 * @param notes closing prose lines, not <code>null</code>
 * @param reference a related document reference, e.g. the invoice a credit note offsets, may be
 *        <code>null</code>
 *
 * @since 12.0.1
 */
public record BusinessDocument(DocumentKind kind, String number, LocalDate issueDate, LocalDate dueDate, Party billTo,
		Party shipTo, List<LineItem> items, BigDecimal taxRate, String currency, PaymentInfo payment,
		List<String> notes, String reference) implements PdfDocument, Serializable {

	/** Scale used for every monetary amount computed by this model. */
	public static final int MONETARY_SCALE = LineItem.MONETARY_SCALE;

	/** Currency applied when the caller does not pick one. */
	public static final String DEFAULT_CURRENCY = "USD";

	/** Payment term applied by {@link Builder#dueInDays(int)} when no due date is set. */
	public static final int DEFAULT_PAYMENT_TERM_DAYS = 30;

	public BusinessDocument {
		Objects.requireNonNull(kind, "Document kind must not be null");
		Objects.requireNonNull(issueDate, "Issue date must not be null");
		Objects.requireNonNull(billTo, "Bill-to party must not be null");
		if (number == null || number.isBlank()) {
			throw new IllegalArgumentException("Document number must not be null or blank");
		}
		if (items == null || items.isEmpty()) {
			throw new IllegalArgumentException("A document must carry at least one line item");
		}
		items = List.copyOf(items);
		notes = (notes == null) ? List.of() : List.copyOf(notes);
		taxRate = (taxRate == null) ? BigDecimal.ZERO : taxRate;
		if (taxRate.signum() < 0) {
			throw new IllegalArgumentException("Tax rate must not be negative, was " + taxRate);
		}
		currency = (currency == null || currency.isBlank()) ? DEFAULT_CURRENCY : currency;
	}

	/**
	 * Gets the sum of the line totals, before tax.
	 * @return the net amount, never <code>null</code>
	 */
	public BigDecimal subtotal() {
		return items.stream().map(LineItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the tax charged on the subtotal.
	 * @return the tax amount, never <code>null</code>
	 */
	public BigDecimal taxAmount() {
		return subtotal().multiply(taxRate).setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * Gets the gross amount, i.e. subtotal plus tax.
	 * @return the total, never <code>null</code>
	 */
	public BigDecimal total() {
		return subtotal().add(taxAmount());
	}

	/**
	 * Gets the printed tax caption including the percentage, e.g. {@code "Tax (23%)"}.
	 * @return the tax caption, never <code>null</code>
	 */
	public String taxLabel() {
		BigDecimal percent = taxRate.multiply(BigDecimal.valueOf(100)).stripTrailingZeros();
		String rendered = (percent.scale() <= 0) ? percent.toBigInteger().toString() : percent.toPlainString();
		return "Tax (" + rendered + "%)";
	}

	@Override
	public String currencyCode() {
		return currency;
	}

	@Override
	public DocumentView describe(DocumentContext context) {
		Objects.requireNonNull(context, "Document context must not be null");
		boolean priced = kind.isPriced();

		DocumentView.Builder view = DocumentView.titled(kind.title()).reference(number)
				.meta("Issue date", context.date(issueDate)).meta(kind.dateLabel(), context.date(dueDate));
		if (reference != null && !reference.isBlank()) {
			view.meta("Reference", reference);
		}
		view.party(billTo.asBlock(shipToCaption())).party((shipTo == null) ? null : shipTo.asBlock("SHIP TO"));

		view.table(columns(priced), rows(context, priced));

		if (priced) {
			view.total("Subtotal", context.money(subtotal()));
			if (taxRate.signum() > 0) {
				view.total(taxLabel(), context.money(taxAmount()));
			}
			view.grandTotal(kind.totalLabel(), context.money(total()));
		}

		if (kind.isPayable()) {
			view.qr(PaymentQr.resolve(context, payment, total(), number));
		}
		notes.forEach(view::note);
		return view.build();
	}

	private String shipToCaption() {
		return (kind == DocumentKind.PURCHASE_ORDER) ? "VENDOR" : "BILL TO";
	}

	private static List<DocumentView.Column> columns(boolean priced) {
		if (!priced) {
			return List.of(DocumentView.Column.text("Description", 8f), DocumentView.Column.text("Qty", 2f));
		}
		return List.of(DocumentView.Column.text("Description", 5f), DocumentView.Column.amount("Qty", 1.2f),
				DocumentView.Column.amount("Unit price", 1.9f), DocumentView.Column.amount("Amount", 1.9f));
	}

	private List<DocumentView.Row> rows(DocumentContext context, boolean priced) {
		List<DocumentView.Row> rows = new ArrayList<>(items.size());
		for (LineItem item : items) {
			if (priced) {
				rows.add(DocumentView.Row.of(item.description(), item.formattedQuantity(),
						context.money(item.unitPrice()), context.money(item.lineTotal())));
			} else {
				rows.add(DocumentView.Row.of(item.description(), item.formattedQuantity()));
			}
		}
		return rows;
	}

	/**
	 * Starts building a tax invoice.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder invoice(String number) {
		return builder(DocumentKind.INVOICE, number);
	}

	/**
	 * Starts building a quotation.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder quotation(String number) {
		return builder(DocumentKind.QUOTATION, number);
	}

	/**
	 * Starts building a proforma invoice.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder proforma(String number) {
		return builder(DocumentKind.PROFORMA, number);
	}

	/**
	 * Starts building a credit note.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder creditNote(String number) {
		return builder(DocumentKind.CREDIT_NOTE, number);
	}

	/**
	 * Starts building a debit note.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder debitNote(String number) {
		return builder(DocumentKind.DEBIT_NOTE, number);
	}

	/**
	 * Starts building a delivery note, which lists quantities without prices.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder deliveryNote(String number) {
		return builder(DocumentKind.DELIVERY_NOTE, number);
	}

	/**
	 * Starts building a purchase order.
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder purchaseOrder(String number) {
		return builder(DocumentKind.PURCHASE_ORDER, number);
	}

	/**
	 * Starts building a document of the given kind.
	 * @param kind what the document is, not <code>null</code>
	 * @param number the document number, not <code>null</code> and not blank
	 * @return a new builder, never <code>null</code>
	 */
	public static Builder builder(DocumentKind kind, String number) {
		return new Builder(kind, number);
	}

	/**
	 * Fluent builder for {@link BusinessDocument}.
	 */
	public static final class Builder {

		private final DocumentKind kind;
		private final String number;
		private final List<LineItem> items = new ArrayList<>();
		private final List<String> notes = new ArrayList<>();

		private LocalDate issueDate = LocalDate.now();
		private LocalDate dueDate;
		private Party billTo;
		private Party shipTo;
		private BigDecimal taxRate = BigDecimal.ZERO;
		private String currency = DEFAULT_CURRENCY;
		private PaymentInfo payment;
		private String reference;

		private Builder(DocumentKind kind, String number) {
			this.kind = Objects.requireNonNull(kind, "Document kind must not be null");
			this.number = number;
		}

		/**
		 * Sets the date of issue, defaulting to today.
		 * @param issueDate the issue date, not <code>null</code>
		 * @return this builder
		 */
		public Builder issuedOn(LocalDate issueDate) {
			this.issueDate = issueDate;
			return this;
		}

		/**
		 * Sets the due, validity or delivery date explicitly.
		 * @param dueDate the date, may be <code>null</code>
		 * @return this builder
		 */
		public Builder dueOn(LocalDate dueDate) {
			this.dueDate = dueDate;
			return this;
		}

		/**
		 * Sets the due date as a payment term counted from the issue date.
		 * @param days the number of days, must not be negative
		 * @return this builder
		 */
		public Builder dueInDays(int days) {
			if (days < 0) {
				throw new IllegalArgumentException("Payment term must not be negative, was " + days);
			}
			this.dueDate = issueDate.plusDays(days);
			return this;
		}

		/**
		 * Sets the addressed party.
		 * @param billTo the party, not <code>null</code>
		 * @return this builder
		 */
		public Builder billTo(Party billTo) {
			this.billTo = billTo;
			return this;
		}

		/**
		 * Sets the addressed party from a name and an inline address.
		 * @param name the party name, not <code>null</code> and not blank
		 * @param addressLines the address lines
		 * @return this builder
		 */
		public Builder billTo(String name, String... addressLines) {
			return billTo(Party.of(name, addressLines));
		}

		/**
		 * Sets the delivery party, printed as a second address block.
		 * @param shipTo the party, may be <code>null</code>
		 * @return this builder
		 */
		public Builder shipTo(Party shipTo) {
			this.shipTo = shipTo;
			return this;
		}

		/**
		 * Adds a priced line.
		 * @param item the line, not <code>null</code>
		 * @return this builder
		 */
		public Builder item(LineItem item) {
			this.items.add(Objects.requireNonNull(item, "Line item must not be null"));
			return this;
		}

		/**
		 * Adds a priced line.
		 * @param description the description, not <code>null</code>
		 * @param quantity the quantity, must not be negative
		 * @param unitPrice the unit price, not <code>null</code>
		 * @return this builder
		 */
		public Builder item(String description, BigDecimal quantity, BigDecimal unitPrice) {
			return item(new LineItem(description, quantity, unitPrice));
		}

		/**
		 * Adds a priced line with a whole-number quantity.
		 * @param description the description, not <code>null</code>
		 * @param quantity the quantity, must not be negative
		 * @param unitPrice the unit price, not <code>null</code>
		 * @return this builder
		 */
		public Builder item(String description, int quantity, BigDecimal unitPrice) {
			return item(new LineItem(description, BigDecimal.valueOf(quantity), unitPrice));
		}

		/**
		 * Adds several priced lines.
		 * @param items the lines, not <code>null</code>
		 * @return this builder
		 */
		public Builder items(List<LineItem> items) {
			Objects.requireNonNull(items, "Line items must not be null").forEach(this::item);
			return this;
		}

		/**
		 * Sets the tax rate as a fraction, e.g. {@code 0.23} for 23%.
		 * @param taxRate the rate, may be <code>null</code> for zero
		 * @return this builder
		 */
		public Builder taxRate(BigDecimal taxRate) {
			this.taxRate = (taxRate == null) ? BigDecimal.ZERO : taxRate;
			return this;
		}

		/**
		 * Sets the tax rate as a percentage, e.g. {@code 23} for 23%.
		 * @param percent the percentage, must not be negative
		 * @return this builder
		 */
		public Builder taxPercent(double percent) {
			return taxRate(BigDecimal.valueOf(percent).divide(BigDecimal.valueOf(100)));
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
		 * Sets a related document reference, e.g. the invoice a credit note offsets.
		 * @param reference the reference, may be <code>null</code>
		 * @return this builder
		 */
		public Builder reference(String reference) {
			this.reference = reference;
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
		 * Sets the payment instructions.
		 * @param payment the payment information, may be <code>null</code>
		 * @return this builder
		 */
		public Builder payment(PaymentInfo payment) {
			this.payment = payment;
			return this;
		}

		/**
		 * Asks for payment by UPI. The amount and the transaction note are filled in from the
		 * document.
		 * @param vpa the virtual payment address, not <code>null</code>
		 * @param payeeName the payee name, not <code>null</code>
		 * @return this builder
		 */
		public Builder payUpi(String vpa, String payeeName) {
			return payment(PaymentInfo.upi(vpa, payeeName));
		}

		/**
		 * Asks for payment by SEPA credit transfer. The amount and the remittance text are filled
		 * in from the document.
		 * @param iban the beneficiary IBAN, not <code>null</code>
		 * @param beneficiaryName the beneficiary name, not <code>null</code>
		 * @return this builder
		 */
		public Builder paySepa(String iban, String beneficiaryName) {
			return payment(PaymentInfo.sepa(iban, beneficiaryName));
		}

		/**
		 * Points the QR code at a hosted copy of the document.
		 * @param url the URL, not <code>null</code>
		 * @return this builder
		 */
		public Builder payOnline(String url) {
			return payment(PaymentInfo.url(url));
		}

		/**
		 * Sets the full UPI parameters, for a caller that needs control over the deep link.
		 * @param upi the UPI parameters, not <code>null</code>
		 * @return this builder
		 */
		public Builder payUpi(BarcodeService.UpiParams upi) {
			return payment(PaymentInfo.upi(upi));
		}

		/**
		 * Sets the full SEPA parameters, for a caller that needs control over the payload.
		 * @param sepa the SEPA parameters, not <code>null</code>
		 * @return this builder
		 */
		public Builder paySepa(BarcodeService.SepaParams sepa) {
			return payment(PaymentInfo.sepa(sepa));
		}

		/**
		 * Builds the document. A payable document with no explicit date falls back to
		 * {@value BusinessDocument#DEFAULT_PAYMENT_TERM_DAYS} day terms.
		 * @return a new immutable {@link BusinessDocument}
		 */
		public BusinessDocument build() {
			LocalDate resolved = dueDate;
			if (resolved == null && kind.isPayable()) {
				resolved = issueDate.plusDays(DEFAULT_PAYMENT_TERM_DAYS);
			}
			return new BusinessDocument(kind, number, issueDate, resolved, billTo, shipTo, items, taxRate, currency,
					payment, notes, reference);
		}

		/**
		 * Adds several priced lines.
		 * @param items the lines, not <code>null</code>
		 * @return this builder
		 */
		public Builder items(LineItem... items) {
			return items(Arrays.asList(items));
		}
	}
}
