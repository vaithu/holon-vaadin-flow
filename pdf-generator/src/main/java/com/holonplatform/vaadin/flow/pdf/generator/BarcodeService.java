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

import com.holonplatform.vaadin.flow.pdf.generator.internal.DefaultBarcodeService;

/**
 * Server-side QR code generator used to embed payment codes into generated PDFs.
 *
 * <p>
 * Three payload flavours are supported:
 * <ul>
 * <li><b>UPI</b> — NPCI Merchant Presented QR deep link, recognised by Indian payment apps</li>
 * <li><b>SEPA</b> — EPC069-12 credit transfer payload, recognised by European bank apps</li>
 * <li><b>Plain text / URL</b> — e.g. "scan to view this invoice online"</li>
 * </ul>
 *
 * <p>
 * Every method returns PNG bytes, which can be handed straight to
 * {@code org.openpdf.text.Image.getInstance(byte[])}.
 *
 * <p>
 * Obtain the default implementation through {@link #get()}.
 *
 * @since 12.0.1
 */
public interface BarcodeService {

	/** Lower bound on the QR side length in pixels; anything smaller scans unreliably. */
	int MIN_QR_SIZE = 80;

	/** Default QR side length in pixels, sized for an invoice corner. */
	int DEFAULT_QR_SIZE = 160;

	/**
	 * Gets the default {@link BarcodeService} implementation, backed by ZXing.
	 * @return the shared default instance, never <code>null</code>
	 */
	static BarcodeService get() {
		return DefaultBarcodeService.INSTANCE;
	}

	/**
	 * Encodes arbitrary text as a square QR code.
	 * @param text the payload to encode, not <code>null</code> and not blank
	 * @param size the side length in pixels, at least {@link #MIN_QR_SIZE}
	 * @return the QR code as PNG bytes, never <code>null</code>
	 * @throws IllegalArgumentException if the text is blank or the size is too small
	 * @throws PdfGenerationException if the payload could not be encoded
	 */
	byte[] generateQrPng(String text, int size);

	/**
	 * Builds a UPI deep link URI per the NPCI Merchant Presented QR specification, in the form
	 * {@code upi://pay?pa=<vpa>&pn=<name>&am=<amount>&cu=INR&tn=<note>}.
	 * @param params the UPI parameters, not <code>null</code>
	 * @return the UPI URI, never <code>null</code>
	 */
	String buildUpiUri(UpiParams params);

	/**
	 * Encodes a UPI deep link as a square QR code.
	 * @param params the UPI parameters, not <code>null</code>
	 * @param size the side length in pixels, at least {@link #MIN_QR_SIZE}
	 * @return the QR code as PNG bytes, never <code>null</code>
	 */
	byte[] generateUpiQrPng(UpiParams params, int size);

	/**
	 * Builds an EPC069-12 SEPA Credit Transfer payload.
	 * @param params the SEPA parameters, not <code>null</code>
	 * @return the SEPA payload, never <code>null</code>
	 */
	String buildSepaUri(SepaParams params);

	/**
	 * Encodes a SEPA Credit Transfer payload as a square QR code.
	 * @param params the SEPA parameters, not <code>null</code>
	 * @param size the side length in pixels, at least {@link #MIN_QR_SIZE}
	 * @return the QR code as PNG bytes, never <code>null</code>
	 */
	byte[] generateSepaQrPng(SepaParams params, int size);

	/**
	 * UPI deep link parameters. Only {@link #vpa()} is required; a blank {@link #currency()}
	 * defaults to {@code INR} and every other blank value is omitted from the URI.
	 *
	 * @param vpa the payee virtual payment address, not <code>null</code>
	 * @param name the payee name, may be <code>null</code>
	 * @param amount the amount to request, may be <code>null</code>
	 * @param currency the ISO 4217 currency code; defaults to {@code INR}
	 * @param note a transaction note, may be <code>null</code>
	 * @param transactionRef a transaction reference, may be <code>null</code>
	 * @param merchantCode the merchant category code, may be <code>null</code>
	 * @param url a callback URL, may be <code>null</code>
	 */
	record UpiParams(String vpa, String name, BigDecimal amount, String currency, String note, String transactionRef,
			String merchantCode, String url) implements Serializable {

		/** Currency assumed when none is supplied. */
		public static final String DEFAULT_CURRENCY = "INR";

		public UpiParams {
			if (currency == null || currency.isBlank()) {
				currency = DEFAULT_CURRENCY;
			}
			if (vpa != null && vpa.isBlank()) {
				vpa = null;
			}
		}

		/**
		 * Creates parameters carrying nothing but the payee address.
		 * @param vpa the payee virtual payment address, not <code>null</code>
		 * @return the UPI parameters
		 */
		public static UpiParams minimal(String vpa) {
			return new UpiParams(vpa, null, null, DEFAULT_CURRENCY, null, null, null, null);
		}

		/**
		 * Creates parameters for the common "pay this amount" case.
		 * @param vpa the payee virtual payment address, not <code>null</code>
		 * @param name the payee name, may be <code>null</code>
		 * @param amount the amount as a decimal string, may be <code>null</code> or blank
		 * @param note a transaction note, may be <code>null</code>
		 * @return the UPI parameters
		 */
		public static UpiParams of(String vpa, String name, String amount, String note) {
			return new UpiParams(vpa, name, (amount == null || amount.isBlank()) ? null : new BigDecimal(amount),
					DEFAULT_CURRENCY, note, null, null, null);
		}
	}

	/**
	 * SEPA / EPC069-12 credit transfer parameters. Only {@link #iban()} is required.
	 *
	 * @param bic the beneficiary BIC, may be <code>null</code>
	 * @param name the beneficiary name, truncated to 70 characters
	 * @param iban the beneficiary IBAN, not <code>null</code>
	 * @param amount the amount in EUR, may be <code>null</code>
	 * @param purpose the four-character SEPA purpose code, may be <code>null</code>
	 * @param structuredReference the ISO 11649 creditor reference, truncated to 35 characters
	 * @param remittanceText free-form remittance information, truncated to 140 characters
	 */
	record SepaParams(String bic, String name, String iban, BigDecimal amount, String purpose,
			String structuredReference, String remittanceText) implements Serializable {
	}
}
