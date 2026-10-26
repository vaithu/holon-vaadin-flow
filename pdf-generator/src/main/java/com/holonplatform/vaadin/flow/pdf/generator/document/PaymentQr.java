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

import java.math.BigDecimal;
import java.util.List;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.layout.DocumentContext;
import com.holonplatform.vaadin.flow.pdf.generator.template.QrPanel;

/**
 * Turns a {@link PaymentInfo} into the payment QR panel printed on a payable document.
 *
 * <p>
 * This is domain-neutral on purpose: an invoice, a debit note and a dunning letter all ask for the
 * same money in the same way, so they all call this rather than each growing their own QR logic.
 *
 * @since 12.0.1
 */
public final class PaymentQr {

	private PaymentQr() {
	}

	/**
	 * Resolves the payment QR to print, choosing in the order UPI, SEPA, online URL.
	 *
	 * <p>
	 * The requested amount and the payment reference are filled in from the arguments when the
	 * caller did not set them on the {@link PaymentInfo}, so {@code PaymentInfo.upi(vpa, payee)}
	 * is enough in practice.
	 *
	 * <p>
	 * Returns <code>null</code> when the context carries no {@link BarcodeService}, when there is
	 * no payment information, or when that payment information is empty — all of which are normal,
	 * so callers can hand the result straight to the document view builder, which ignores a null
	 * panel.
	 * @param context the document context, not <code>null</code>
	 * @param payment the payment information, may be <code>null</code>
	 * @param amount the amount being requested, may be <code>null</code>
	 * @param reference the payment reference, typically the document number, may be
	 *        <code>null</code>
	 * @return the QR panel, or <code>null</code> when there is nothing to render
	 */
	public static QrPanel resolve(DocumentContext context, PaymentInfo payment, BigDecimal amount, String reference) {
		BarcodeService barcodes = (context == null) ? null : context.barcodes();
		if (barcodes == null || payment == null || payment.isEmpty()) {
			return null;
		}

		if (payment.upi() != null) {
			BarcodeService.UpiParams upi = completed(payment.upi(), amount, reference);
			return new QrPanel(barcodes.generateUpiQrPng(upi, BarcodeService.DEFAULT_QR_SIZE), "Scan to pay via UPI",
					List.of("Payee: " + orDash(upi.name()),
							"Amount: " + ((upi.amount() == null) ? orDash(null) : context.money(upi.amount()))));
		}
		if (payment.sepa() != null) {
			BarcodeService.SepaParams sepa = completed(payment.sepa(), amount, reference);
			return new QrPanel(barcodes.generateSepaQrPng(sepa, BarcodeService.DEFAULT_QR_SIZE), "Scan to pay via SEPA",
					List.of("Beneficiary: " + orDash(sepa.name()), "IBAN: " + orDash(sepa.iban())));
		}
		return new QrPanel(barcodes.generateQrPng(payment.onlineUrl(), BarcodeService.DEFAULT_QR_SIZE),
				"Scan to view this document online", List.of(payment.onlineUrl()));
	}

	private static BarcodeService.UpiParams completed(BarcodeService.UpiParams upi, BigDecimal amount,
			String reference) {
		if (upi.amount() != null && upi.note() != null) {
			return upi;
		}
		return new BarcodeService.UpiParams(upi.vpa(), upi.name(), (upi.amount() != null) ? upi.amount() : amount,
				upi.currency(), (upi.note() != null) ? upi.note() : reference, upi.transactionRef(),
				upi.merchantCode(), upi.url());
	}

	private static BarcodeService.SepaParams completed(BarcodeService.SepaParams sepa, BigDecimal amount,
			String reference) {
		if (sepa.amount() != null && sepa.remittanceText() != null) {
			return sepa;
		}
		return new BarcodeService.SepaParams(sepa.bic(), sepa.name(), sepa.iban(),
				(sepa.amount() != null) ? sepa.amount() : amount, sepa.purpose(), sepa.structuredReference(),
				(sepa.remittanceText() != null) ? sepa.remittanceText() : reference);
	}

	private static String orDash(String value) {
		return (value == null || value.isBlank()) ? "\u2014" : value;
	}
}
