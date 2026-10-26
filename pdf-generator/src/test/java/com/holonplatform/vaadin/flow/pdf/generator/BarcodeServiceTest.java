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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

class BarcodeServiceTest {

	private static final byte[] PNG_MAGIC = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };

	private final BarcodeService svc = BarcodeService.get();

	@Test
	void generateQrPng_returns_valid_png() {
		byte[] png = svc.generateQrPng("hello world", BarcodeService.DEFAULT_QR_SIZE);

		assertThat(png).isNotNull().hasSizeGreaterThan(100);
		assertThat(png[0]).isEqualTo(PNG_MAGIC[0]);
		assertThat(png[1]).isEqualTo(PNG_MAGIC[1]);
		assertThat(png[2]).isEqualTo(PNG_MAGIC[2]);
		assertThat(png[3]).isEqualTo(PNG_MAGIC[3]);
	}

	@Test
	void generateQrPng_decodes_back_to_original_text() throws Exception {
		String payload = "https://example.com/pay/INV-2026-XYZ?amount=1234.56";
		assertThat(decodeQrFromPng(svc.generateQrPng(payload, 200))).isEqualTo(payload);
	}

	@Test
	void generateQrPng_rejects_blank_text() {
		assertThatThrownBy(() -> svc.generateQrPng("", 160)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("text");
		assertThatThrownBy(() -> svc.generateQrPng(null, 160)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("text");
		assertThatThrownBy(() -> svc.generateQrPng("   ", 160)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("text");
	}

	@Test
	void generateQrPng_rejects_undersize_dimensions() {
		assertThatThrownBy(() -> svc.generateQrPng("hello", 50)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("at least");
		assertThatThrownBy(() -> svc.generateQrPng("hello", 0)).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("at least");
	}

	@Test
	void generateQrPng_produces_correct_image_dimensions() throws Exception {
		int size = 200;
		BufferedImage img = ImageIO.read(new ByteArrayInputStream(svc.generateQrPng("x", size)));
		assertThat(img).isNotNull();
		assertThat(img.getWidth()).isEqualTo(size);
		assertThat(img.getHeight()).isEqualTo(size);
	}

	@Test
	void buildUpiUri_minimal_params_includes_only_required_fields() {
		String uri = svc.buildUpiUri(BarcodeService.UpiParams.minimal("acme@upi"));
		assertThat(uri).startsWith("upi://pay?");
		assertThat(uri).contains("pa=acme%40upi");
		assertThat(uri).contains("cu=INR");
		assertThat(uri).doesNotContain("pn=");
		assertThat(uri).doesNotContain("am=");
		assertThat(uri).doesNotContain("tn=");
	}

	@Test
	void buildUpiUri_full_params_url_encodes_all_fields() {
		BarcodeService.UpiParams p = new BarcodeService.UpiParams("merchant@hdfc", "Acme Logistics & Sons",
				new BigDecimal("1234.56"), "INR", "INV-2026-0001 payment", "REF-001", "5814",
				"https://example.com/i/INV-2026-0001");

		String uri = svc.buildUpiUri(p);
		assertThat(uri).startsWith("upi://pay?");
		assertThat(uri).contains("pa=merchant%40hdfc");
		assertThat(uri).contains("pn=Acme+Logistics+%26+Sons");
		assertThat(uri).contains("am=1234.56");
		assertThat(uri).contains("cu=INR");
		assertThat(uri).contains("tn=INV-2026-0001+payment");
		assertThat(uri).contains("tr=REF-001");
		assertThat(uri).contains("mc=5814");
		assertThat(uri).contains("url=https%3A%2F%2Fexample.com%2Fi%2FINV-2026-0001");
	}

	@Test
	void buildUpiUri_rejects_missing_vpa() {
		assertThatThrownBy(() -> svc.buildUpiUri(null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> svc
				.buildUpiUri(new BarcodeService.UpiParams(null, "X", null, "INR", null, null, null, null)))
						.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("VPA");
		assertThatThrownBy(() -> svc
				.buildUpiUri(new BarcodeService.UpiParams("   ", "X", null, "INR", null, null, null, null)))
						.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("VPA");
	}

	@Test
	void generateUpiQrPng_decodes_back_to_valid_upi_uri() throws Exception {
		BarcodeService.UpiParams p = BarcodeService.UpiParams.of("merchant@upi", "Test Merchant", "999.50",
				"INV-001 test");
		String decoded = decodeQrFromPng(svc.generateUpiQrPng(p, 200));
		assertThat(decoded).startsWith("upi://pay?");
		assertThat(decoded).contains("pa=merchant%40upi");
		assertThat(decoded).contains("am=999.50");
		assertThat(decoded).contains("cu=INR");
	}

	@Test
	void buildSepaUri_emits_required_header_lines() {
		BarcodeService.SepaParams p = new BarcodeService.SepaParams("DEUTDEFFXXX", "Max Mustermann",
				"DE89370400440532013000", null, null, null, null);

		// limit=-1 so trailing empty fields are preserved
		String[] lines = svc.buildSepaUri(p).split("\n", -1);
		assertThat(lines).hasSize(11);
		assertThat(lines[0]).isEqualTo("BCD");
		assertThat(lines[1]).isEqualTo("002");
		assertThat(lines[2]).isEqualTo("1");
		assertThat(lines[3]).isEqualTo("SCT");
		assertThat(lines[4]).isEqualTo("DEUTDEFFXXX");
		assertThat(lines[5]).isEqualTo("Max Mustermann");
		assertThat(lines[6]).isEqualTo("DE89370400440532013000");
		assertThat(lines[7]).isEmpty();
		assertThat(lines[8]).isEmpty();
		assertThat(lines[9]).isEmpty();
		assertThat(lines[10]).isEmpty();
	}

	@Test
	void buildSepaUri_with_amount_prefixes_EUR() {
		BarcodeService.SepaParams p = new BarcodeService.SepaParams("DEUTDEFFXXX", "Max",
				"DE89370400440532013000", new BigDecimal("123.45"), null, null, null);
		assertThat(svc.buildSepaUri(p).split("\n")[7]).isEqualTo("EUR123.45");
	}

	@Test
	void buildSepaUri_caps_long_strings_to_spec_limits() {
		String hugeName = "x".repeat(200);
		String hugeRemittance = "y".repeat(200);
		BarcodeService.SepaParams p = new BarcodeService.SepaParams("DEUTDEFFXXX", hugeName,
				"DE89370400440532013000", null, "ABCDE", "RF18" + hugeRemittance, hugeRemittance);

		String[] lines = svc.buildSepaUri(p).split("\n");
		assertThat(lines[5]).hasSize(70);
		assertThat(lines[8]).hasSize(4);
		assertThat(lines[9]).hasSize(35);
		assertThat(lines[10]).hasSize(140);
	}

	@Test
	void buildSepaUri_rejects_missing_iban() {
		assertThatThrownBy(() -> svc.buildSepaUri(null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> svc
				.buildSepaUri(new BarcodeService.SepaParams("BIC", "Name", null, null, null, null, null)))
						.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("IBAN");
		assertThatThrownBy(() -> svc
				.buildSepaUri(new BarcodeService.SepaParams("BIC", "Name", "  ", null, null, null, null)))
						.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("IBAN");
	}

	@Test
	void generateSepaQrPng_decodes_back_to_valid_sepa_uri() throws Exception {
		BarcodeService.SepaParams p = new BarcodeService.SepaParams("DEUTDEFFXXX", "Acme Logistics GmbH",
				"DE89370400440532013000", new BigDecimal("1234.56"), null, null, "Invoice INV-2026-0001");

		String[] lines = decodeQrFromPng(svc.generateSepaQrPng(p, 200)).split("\n");
		assertThat(lines[0]).isEqualTo("BCD");
		assertThat(lines[3]).isEqualTo("SCT");
		assertThat(lines[6]).isEqualTo("DE89370400440532013000");
		assertThat(lines[7]).isEqualTo("EUR1234.56");
	}

	/** Round-trip verification: the PNG is well-formed and carries the expected payload. */
	private static String decodeQrFromPng(byte[] png) throws Exception {
		BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
		assertThat(img).as("PNG should decode to an image").isNotNull();
		BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(img)));
		return new MultiFormatReader().decode(bitmap).getText();
	}
}
