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
package com.holonplatform.vaadin.flow.pdf.generator.template;

import java.util.List;
import java.util.Optional;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.PaymentInfo;

/**
 * The resolved payment QR code for an invoice: the encoded image plus the caption lines that
 * explain it. Each template decides where and how to lay this out.
 *
 * @param png the QR code as PNG bytes, never <code>null</code>
 * @param headline the one-line call to action, never <code>null</code>
 * @param details supporting caption lines, never <code>null</code>
 *
 * @since 12.0.1
 */
public record PaymentQr(byte[] png, String headline, List<String> details) {

	public PaymentQr {
		png = png.clone();
		details = List.copyOf(details);
	}

	@Override
	public byte[] png() {
		return png.clone();
	}

	/**
	 * Resolves the payment QR for the invoice being rendered, in the order UPI, SEPA, online URL.
	 * <p>
	 * Returns an empty Optional when the context carries no {@link BarcodeService}, when the
	 * invoice has no {@link PaymentInfo}, or when that payment info is empty — all of which are
	 * normal, so templates can simply skip the panel.
	 * @param context the render context, not <code>null</code>
	 * @return the resolved QR, or an empty Optional when there is nothing to render
	 */
	public static Optional<PaymentQr> resolve(RenderContext context) {
		BarcodeService barcodes = context.barcodes();
		Invoice invoice = context.invoice();
		PaymentInfo payment = invoice.payment();
		if (barcodes == null || payment == null || payment.isEmpty()) {
			return Optional.empty();
		}

		if (payment.upi() != null) {
			BarcodeService.UpiParams upi = payment.upi();
			return Optional.of(new PaymentQr(barcodes.generateUpiQrPng(upi, BarcodeService.DEFAULT_QR_SIZE),
					"Scan to pay via UPI",
					List.of("Payee: " + orDash(upi.name()), "Amount: "
							+ (upi.amount() == null ? orDash(null) : upi.amount().toPlainString()))));
		}
		if (payment.sepa() != null) {
			BarcodeService.SepaParams sepa = payment.sepa();
			return Optional.of(new PaymentQr(barcodes.generateSepaQrPng(sepa, BarcodeService.DEFAULT_QR_SIZE),
					"Scan to pay via SEPA",
					List.of("Beneficiary: " + orDash(sepa.name()), "IBAN: " + orDash(sepa.iban()))));
		}
		return Optional.of(new PaymentQr(barcodes.generateQrPng(payment.onlineUrl(), BarcodeService.DEFAULT_QR_SIZE),
				"Scan to view this invoice online", List.of(payment.onlineUrl())));
	}

	private static String orDash(String value) {
		return (value == null || value.isBlank()) ? "—" : value;
	}
}
