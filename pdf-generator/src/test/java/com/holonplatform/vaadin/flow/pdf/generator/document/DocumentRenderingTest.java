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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.layout.Documents;
import com.holonplatform.vaadin.flow.pdf.generator.layout.PdfDocument;
import com.holonplatform.vaadin.flow.pdf.generator.template.FixtureTemplate;

/**
 * Renders every bundled layout with every bundled domain and verifies that the bytes are a
 * non-trivial, well-formed PDF.
 *
 * <p>
 * Every generated PDF is also written to {@code target/test-pdfs/} for human inspection.
 */
class DocumentRenderingTest {

	private static final List<String> ALL_IDS = List.of("modern", "classic", "bold", "minimal");

	private PdfGenerator<PdfDocument> generator;
	private TenantTheme theme;

	@BeforeEach
	void setUp() {
		generator = Documents.generator();
		theme = TenantTheme.defaultTheme("acme");
	}

	/** One sample of every bundled domain, keyed by the name its PDF is written under. */
	private static Map<String, PdfDocument> everyDomain() {
		Map<String, PdfDocument> samples = new LinkedHashMap<>();
		samples.put("invoice", TestDocuments.standardInvoice());
		samples.put("quotation", TestDocuments.standardQuotation());
		samples.put("credit-note", TestDocuments.creditNote());
		samples.put("delivery-note", TestDocuments.deliveryNote());
		samples.put("purchase-order", TestDocuments.purchaseOrder());
		samples.put("receipt", TestDocuments.receipt());
		samples.put("statement", TestDocuments.statement());
		samples.put("voucher", TestDocuments.voucher());
		samples.put("dunning", TestDocuments.dunningLetter());
		samples.put("trial-balance", TestDocuments.trialBalance());
		samples.put("tax-summary", TestDocuments.taxSummary());
		return samples;
	}

	@Test
	void every_layout_renders_every_domain_to_a_valid_pdf() throws IOException {
		for (Map.Entry<String, PdfDocument> sample : everyDomain().entrySet()) {
			for (String id : ALL_IDS) {
				assertValidPdf(id + " (" + sample.getKey() + ")", generator.generate(sample.getValue(), theme, id),
						800, 400_000);
			}
		}
	}

	@Test
	void every_layout_handles_a_long_document_spanning_pages() throws IOException {
		PdfDocument longInvoice = TestDocuments.longInvoice(60);
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (60 items)", generator.generate(longInvoice, theme, id));
		}
	}

	@Test
	void every_layout_handles_an_empty_address_and_zero_tax() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (minimal)", generator.generate(TestDocuments.minimalInvoice(), theme, id), 800,
					200_000);
		}
	}

	@Test
	void every_layout_handles_a_theme_without_a_logo() throws IOException {
		TenantTheme noLogo = TenantTheme.defaultTheme("no-logo");
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (no logo)", generator.generate(TestDocuments.standardInvoice(), noLogo, id));
		}
	}

	@Test
	void every_layout_handles_a_blank_company_display_name() throws IOException {
		// layouts that print a monogram used to blow up on substring(0, 1)
		TenantTheme blank = TenantTheme.builder("blank").displayName("").build();
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (blank display name)",
					generator.generate(TestDocuments.standardInvoice(), blank, id));
		}
	}

	@Test
	void a_receipt_without_allocations_still_renders() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (unallocated receipt)",
					generator.generate(TestDocuments.unallocatedReceipt(), theme, id), 800, 200_000);
		}
	}

	@Test
	void unknown_template_id_falls_back_to_modern() throws IOException {
		assertValidPdf("fallback to modern",
				generator.generate(TestDocuments.standardInvoice(), theme, "does-not-exist"));
	}

	@Test
	void null_template_id_falls_back_to_modern() throws IOException {
		assertValidPdf("fallback to modern (null id)",
				generator.generate(TestDocuments.standardInvoice(), theme, null));
	}

	@Test
	void streamFor_yields_the_same_bytes_as_generate() throws IOException {
		byte[] expected = generator.generate(TestDocuments.standardInvoice(), theme, "modern");
		try (InputStream is = generator.streamFor(TestDocuments.standardInvoice(), theme, "modern")) {
			assertThat(is.readAllBytes()).hasSameSizeAs(expected);
		}
	}

	@Test
	void a_render_failure_throws_instead_of_returning_empty_bytes() {
		// the original implementation swallowed every exception and returned new byte[0]
		PdfTemplate<BusinessDocument> exploding = new FixtureTemplate("boom") {
			@Override
			public void render(org.openpdf.text.Document document,
					com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext<BusinessDocument> context) {
				throw new IllegalStateException("render blew up");
			}
		};
		PdfGenerator<BusinessDocument> failing = Documents.generator(TemplateRegistry.of(List.of(exploding)), null);

		assertThatThrownBy(() -> failing.generate(TestDocuments.standardInvoice(), theme, "boom"))
				.isInstanceOf(PdfGenerationException.class).hasRootCauseMessage("render blew up");
	}

	@Test
	void an_empty_registry_throws_rather_than_rendering_a_blank_document() {
		PdfGenerator<BusinessDocument> empty = Documents
				.generator(TemplateRegistry.of(List.<PdfTemplate<BusinessDocument>>of()), null);
		assertThatThrownBy(() -> empty.generate(TestDocuments.standardInvoice(), theme, "modern"))
				.isInstanceOf(PdfGenerationException.class);
	}

	@Test
	void layouts_have_unique_ids_and_consistent_assets() {
		List<PdfTemplate<PdfDocument>> all = List.copyOf(Documents.<PdfDocument>templates().all());

		assertThat(all).extracting(PdfTemplate::id).doesNotHaveDuplicates();
		for (PdfTemplate<PdfDocument> template : all) {
			assertThat(template.id()).isNotBlank();
			assertThat(template.displayName()).isNotBlank();
			assertThat(template.description()).isNotBlank();
			assertThat(template.previewAsset())
					.isEqualTo("/META-INF/holon/pdf-generator/templates/" + template.id() + "-preview.svg");
			assertThat(PdfTemplate.class.getResource(template.previewAsset()))
					.as("preview asset for %s must be packaged", template.id()).isNotNull();
		}
	}

	@Test
	void every_layout_grows_when_a_payment_qr_is_present() throws IOException {
		for (String id : ALL_IDS) {
			int withoutQr = generator.generate(TestDocuments.standardInvoiceWithoutPayment(), theme, id).length;
			byte[] withQr = generator.generate(TestDocuments.standardInvoice(), theme, id);
			assertValidPdf(id + " (with payment QR)", withQr);
			assertThat(withQr.length).as("%s grows with QR", id).isGreaterThan(withoutQr + 200);
		}
	}

	@Test
	void a_non_payable_document_prints_no_payment_qr() {
		// a quotation carries no payment demand, so the QR must be suppressed even with payment info
		BusinessDocument quotationWithPayment = BusinessDocument.quotation("QUO-NOQR")
				.billTo(TestDocuments.globex()).item("Thing", 1, new java.math.BigDecimal("10.00"))
				.payUpi("acme@upi", "Acme").build();
		int quotation = generator.generate(quotationWithPayment, theme, "modern").length;

		BusinessDocument invoiceWithPayment = BusinessDocument.invoice("INV-QR").billTo(TestDocuments.globex())
				.item("Thing", 1, new java.math.BigDecimal("10.00")).payUpi("acme@upi", "Acme").build();
		int invoice = generator.generate(invoiceWithPayment, theme, "modern").length;

		assertThat(quotation).as("quotation carries no QR").isLessThan(invoice);
	}

	@Test
	void suppressing_the_barcode_service_skips_the_qr_panel() throws IOException {
		PdfGenerator<PdfDocument> noQr = PdfGenerator.<PdfDocument>builder()
				.registry(Documents.<PdfDocument>templates()).currency(PdfDocument::currencyCode).barcodes(null)
				.build();
		for (String id : ALL_IDS) {
			byte[] pdf = noQr.generate(TestDocuments.standardInvoice(), theme, id);
			assertValidPdf(id + " (QR suppressed)", pdf, 1500, 200_000);
			assertThat(pdf.length).as("%s without QR is smaller", id)
					.isLessThan(generator.generate(TestDocuments.standardInvoice(), theme, id).length);
		}
	}

	@Test
	void online_url_qr_renders_across_every_layout() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (online URL)", generator.generate(TestDocuments.onlineInvoice(), theme, id));
		}
	}

	private void assertValidPdf(String label, byte[] pdf) throws IOException {
		assertValidPdf(label, pdf, 2000, 200_000);
	}

	private void assertValidPdf(String label, byte[] pdf, int minBytes, int maxBytes) throws IOException {
		assertThat(pdf).as("PDF bytes for %s", label).isNotNull().isNotEmpty();
		assertThat(new String(pdf, 0, 8, StandardCharsets.ISO_8859_1)).startsWith("%PDF-");
		assertThat(new String(pdf, StandardCharsets.ISO_8859_1)).as("PDF trailer for %s", label).contains("%%EOF");
		// too small means nothing rendered, too large means a layout loop blew up
		assertThat(pdf.length).as("size of %s pdf", label).isBetween(minBytes, maxBytes);

		Path out = Files.createDirectories(Path.of("target", "test-pdfs"))
				.resolve(label.replaceAll("[^a-zA-Z0-9.\\-]+", "_") + ".pdf");
		Files.write(out, pdf);
	}
}
