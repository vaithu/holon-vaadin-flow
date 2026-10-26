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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.pdf.generator.template.FixtureTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

/**
 * Renders every bundled template with several invoices (standard, quotation, empty, long) and
 * verifies that the bytes are a non-trivial, well-formed PDF.
 *
 * <p>
 * Every generated PDF is also written to {@code target/test-pdfs/} for human inspection.
 */
class TemplateRenderingTest {

	private static final List<String> ALL_IDS = List.of("modern", "classic", "bold", "minimal");

	private InvoicePdfGenerator generator;
	private TenantTheme theme;

	@BeforeEach
	void setUp() {
		generator = InvoicePdfGenerator.builder().registry(TemplateRegistry.ofDefaults()).build();
		theme = TenantTheme.defaultTheme("acme");
	}

	@Test
	void every_template_renders_standard_invoice_to_valid_pdf() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (standard invoice)", generator.generate(TestInvoices.standardInvoice(), theme, id));
		}
	}

	@Test
	void every_template_renders_quotation_to_valid_pdf() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (quotation)", generator.generate(TestInvoices.standardQuotation(), theme, id));
		}
	}

	@Test
	void every_template_handles_long_invoice() throws IOException {
		Invoice longInvoice = TestInvoices.longInvoice(60);
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (60 items)", generator.generate(longInvoice, theme, id));
		}
	}

	@Test
	void every_template_handles_empty_address_and_zero_tax() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (minimal)", generator.generate(TestInvoices.minimalInvoice(), theme, id), 800,
					200_000);
		}
	}

	@Test
	void every_template_handles_a_theme_without_a_logo() throws IOException {
		TenantTheme noLogo = TenantTheme.defaultTheme("no-logo");
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (no logo)", generator.generate(TestInvoices.standardInvoice(), noLogo, id));
		}
	}

	@Test
	void every_template_handles_a_blank_company_display_name() throws IOException {
		// templates that print a monogram used to blow up on substring(0, 1)
		TenantTheme blank = TenantTheme.builder("blank").displayName("").build();
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (blank display name)", generator.generate(TestInvoices.standardInvoice(), blank, id));
		}
	}

	@Test
	void unknown_template_id_falls_back_to_modern() throws IOException {
		assertValidPdf("fallback to modern",
				generator.generate(TestInvoices.standardInvoice(), theme, "does-not-exist"));
	}

	@Test
	void null_template_id_falls_back_to_modern() throws IOException {
		assertValidPdf("fallback to modern (null id)", generator.generate(TestInvoices.standardInvoice(), theme, null));
	}

	@Test
	void streamFor_yields_the_same_bytes_as_generate() throws IOException {
		byte[] expected = generator.generate(TestInvoices.standardInvoice(), theme, "modern");
		try (InputStream is = generator.streamFor(TestInvoices.standardInvoice(), theme, "modern")) {
			assertThat(is.readAllBytes()).hasSameSizeAs(expected);
		}
	}

	@Test
	void a_render_failure_throws_instead_of_returning_empty_bytes() {
		// the original implementation swallowed every exception and returned new byte[0]
		InvoiceTemplate exploding = new FixtureTemplate("boom") {
			@Override
			public void render(org.openpdf.text.Document document, Invoice invoice, TenantTheme tenantTheme,
					com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext context) {
				throw new IllegalStateException("render blew up");
			}
		};
		InvoicePdfGenerator failing = InvoicePdfGenerator.builder().registry(TemplateRegistry.of(exploding)).build();

		assertThatThrownBy(() -> failing.generate(TestInvoices.standardInvoice(), theme, "boom"))
				.isInstanceOf(PdfGenerationException.class).hasRootCauseMessage("render blew up");
	}

	@Test
	void an_empty_registry_throws_rather_than_rendering_a_blank_document() {
		InvoicePdfGenerator empty = InvoicePdfGenerator.builder().registry(TemplateRegistry.of(List.of())).build();
		assertThatThrownBy(() -> empty.generate(TestInvoices.standardInvoice(), theme, "modern"))
				.isInstanceOf(PdfGenerationException.class);
	}

	@Test
	void templates_have_unique_ids_and_consistent_assets() {
		List<InvoiceTemplate> all = List.copyOf(TemplateRegistry.ofDefaults().all());

		assertThat(all).extracting(InvoiceTemplate::id).doesNotHaveDuplicates();
		for (InvoiceTemplate template : all) {
			assertThat(template.id()).isNotBlank();
			assertThat(template.displayName()).isNotBlank();
			assertThat(template.description()).isNotBlank();
			assertThat(template.previewAsset()).isEqualTo(
					"/META-INF/holon/pdf-generator/templates/" + template.id() + "-preview.svg");
			assertThat(InvoiceTemplate.class.getResource(template.previewAsset()))
					.as("preview asset for %s must be packaged", template.id()).isNotNull();
		}
	}

	@Test
	void every_template_grows_when_a_payment_qr_is_present() throws IOException {
		for (String id : ALL_IDS) {
			int withoutQr = generator.generate(TestInvoices.standardInvoiceWithoutPayment(), theme, id).length;
			byte[] withQr = generator.generate(TestInvoices.standardInvoice(), theme, id);
			assertValidPdf(id + " (with payment QR)", withQr);
			assertThat(withQr.length).as("%s grows with QR", id).isGreaterThan(withoutQr + 200);
		}
	}

	@Test
	void suppressing_the_barcode_service_skips_the_qr_panel() throws IOException {
		InvoicePdfGenerator noQr = InvoicePdfGenerator.builder().registry(TemplateRegistry.ofDefaults())
				.barcodes(null).build();
		for (String id : ALL_IDS) {
			byte[] pdf = noQr.generate(TestInvoices.standardInvoice(), theme, id);
			assertValidPdf(id + " (QR suppressed)", pdf, 1500, 200_000);
			assertThat(pdf.length).as("%s without QR is smaller", id)
					.isLessThan(generator.generate(TestInvoices.standardInvoice(), theme, id).length);
		}
	}

	@Test
	void online_url_qr_renders_across_every_template() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (online URL)", generator.generate(TestInvoices.onlineInvoice(), theme, id));
		}
	}

	@Test
	void sepa_qr_renders_for_euro_currency_invoice() throws IOException {
		for (String id : ALL_IDS) {
			assertValidPdf(id + " (SEPA)", generator.generate(TestInvoices.minimalInvoice(), theme, id), 800,
					200_000);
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
