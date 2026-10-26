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

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;

/**
 * Optional payment information carried by a payable document.
 *
 * <p>
 * Layouts render at most one payment QR code, resolved in the order UPI, SEPA, online URL.
 *
 * @param upi UPI deep link parameters for Indian payments, may be <code>null</code>
 * @param sepa SEPA / EPC069-12 parameters for Euro payments, may be <code>null</code>
 * @param onlineUrl a URL to a hosted copy of the document, may be <code>null</code>
 *
 * @since 12.0.1
 */
public record PaymentInfo(BarcodeService.UpiParams upi, BarcodeService.SepaParams sepa, String onlineUrl)
		implements Serializable {

	/**
	 * Gets whether this instance carries no payment information at all.
	 * @return <code>true</code> when nothing is set
	 */
	public boolean isEmpty() {
		return upi == null && sepa == null && (onlineUrl == null || onlineUrl.isBlank());
	}

	/**
	 * Creates payment information pointing at a hosted copy of the document.
	 * @param url the document URL, not <code>null</code>
	 * @return the payment information
	 */
	public static PaymentInfo url(String url) {
		return new PaymentInfo(null, null, url);
	}

	/**
	 * Creates UPI payment information.
	 * @param upi the UPI parameters, not <code>null</code>
	 * @return the payment information
	 */
	public static PaymentInfo upi(BarcodeService.UpiParams upi) {
		return new PaymentInfo(upi, null, null);
	}

	/**
	 * Creates UPI payment information for the common "pay this document" case. The requested
	 * amount and the transaction note are filled in from the document being rendered.
	 * @param vpa the payee virtual payment address, not <code>null</code>
	 * @param payeeName the payee name, may be <code>null</code>
	 * @return the payment information
	 */
	public static PaymentInfo upi(String vpa, String payeeName) {
		return upi(BarcodeService.UpiParams.of(vpa, payeeName, null, null));
	}

	/**
	 * Creates SEPA payment information.
	 * @param sepa the SEPA parameters, not <code>null</code>
	 * @return the payment information
	 */
	public static PaymentInfo sepa(BarcodeService.SepaParams sepa) {
		return new PaymentInfo(null, sepa, null);
	}

	/**
	 * Creates SEPA payment information for the common "pay this document" case. The amount and the
	 * remittance text are filled in from the document being rendered.
	 * @param iban the beneficiary IBAN, not <code>null</code>
	 * @param beneficiaryName the beneficiary name, may be <code>null</code>
	 * @return the payment information
	 */
	public static PaymentInfo sepa(String iban, String beneficiaryName) {
		return sepa(new BarcodeService.SepaParams(null, beneficiaryName, iban, null, null, null, null));
	}
}
