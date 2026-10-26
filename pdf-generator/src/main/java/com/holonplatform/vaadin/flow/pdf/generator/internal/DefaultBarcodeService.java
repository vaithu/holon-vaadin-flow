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
package com.holonplatform.vaadin.flow.pdf.generator.internal;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

import javax.imageio.ImageIO;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException;

/**
 * Default {@link BarcodeService} implementation, backed by ZXing.
 *
 * <p>
 * Stateless and thread-safe; use the shared {@link #INSTANCE}.
 *
 * @since 12.0.1
 */
public final class DefaultBarcodeService implements BarcodeService {

	/** Shared singleton instance. */
	public static final BarcodeService INSTANCE = new DefaultBarcodeService();

	/** EPC069-12 field length limits. */
	private static final int SEPA_NAME_MAX = 70;
	private static final int SEPA_PURPOSE_MAX = 4;
	private static final int SEPA_REFERENCE_MAX = 35;
	private static final int SEPA_REMITTANCE_MAX = 140;

	private DefaultBarcodeService() {
	}

	@Override
	public byte[] generateQrPng(String text, int size) {
		if (text == null || text.isBlank()) {
			throw new IllegalArgumentException("QR payload text must not be null or blank");
		}
		if (size < MIN_QR_SIZE) {
			throw new IllegalArgumentException("QR size must be at least " + MIN_QR_SIZE + " pixels, was " + size);
		}

		Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
		hints.put(EncodeHintType.MARGIN, 1);
		hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
		// medium error correction (~15%) still scans with a small logo overlay
		hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);

		try {
			BitMatrix matrix = new MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
			BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(image, "PNG", out);
			return out.toByteArray();
		} catch (WriterException | IOException e) {
			throw new PdfGenerationException("Failed to encode QR code payload", e);
		}
	}

	@Override
	public String buildUpiUri(UpiParams params) {
		if (params == null) {
			throw new IllegalArgumentException("UPI parameters must not be null");
		}
		if (params.vpa() == null || params.vpa().isBlank()) {
			throw new IllegalArgumentException("UPI payee address (VPA) is required");
		}

		StringBuilder sb = new StringBuilder("upi://pay?");
		sb.append("pa=").append(encode(params.vpa()));
		appendIfPresent(sb, "pn", params.name());
		if (params.amount() != null) {
			sb.append("&am=").append(params.amount().toPlainString());
		}
		sb.append("&cu=").append(encode(params.currency()));
		appendIfPresent(sb, "tn", params.note());
		appendIfPresent(sb, "tr", params.transactionRef());
		appendIfPresent(sb, "mc", params.merchantCode());
		appendIfPresent(sb, "url", params.url());
		return sb.toString();
	}

	@Override
	public byte[] generateUpiQrPng(UpiParams params, int size) {
		return generateQrPng(buildUpiUri(params), size);
	}

	@Override
	public String buildSepaUri(SepaParams params) {
		if (params == null) {
			throw new IllegalArgumentException("SEPA parameters must not be null");
		}
		if (params.iban() == null || params.iban().isBlank()) {
			throw new IllegalArgumentException("SEPA beneficiary IBAN is required");
		}

		StringBuilder sb = new StringBuilder();
		sb.append("BCD").append('\n'); // 1 service tag
		sb.append("002").append('\n'); // 2 version
		sb.append('1').append('\n'); // 3 character set: UTF-8
		sb.append("SCT").append('\n'); // 4 identification: SEPA Credit Transfer
		sb.append(params.bic() == null ? "" : params.bic()).append('\n'); // 5
		sb.append(truncate(params.name(), SEPA_NAME_MAX)).append('\n'); // 6
		sb.append(params.iban()).append('\n'); // 7
		if (params.amount() != null) { // 8 amount, EUR only
			sb.append("EUR").append(params.amount().toPlainString());
		}
		sb.append('\n');
		sb.append(truncate(params.purpose(), SEPA_PURPOSE_MAX)).append('\n'); // 9
		sb.append(truncate(params.structuredReference(), SEPA_REFERENCE_MAX)).append('\n'); // 10
		sb.append(truncate(params.remittanceText(), SEPA_REMITTANCE_MAX)); // 11
		return sb.toString();
	}

	@Override
	public byte[] generateSepaQrPng(SepaParams params, int size) {
		return generateQrPng(buildSepaUri(params), size);
	}

	private static void appendIfPresent(StringBuilder sb, String key, String value) {
		if (value != null && !value.isBlank()) {
			sb.append('&').append(key).append('=').append(encode(value));
		}
	}

	private static String encode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	private static String truncate(String value, int max) {
		if (value == null) {
			return "";
		}
		return (value.length() <= max) ? value : value.substring(0, max);
	}
}
