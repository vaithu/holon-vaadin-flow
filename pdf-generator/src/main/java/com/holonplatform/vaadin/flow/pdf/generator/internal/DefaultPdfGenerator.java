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

import java.io.ByteArrayOutputStream;
import java.util.Objects;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.Invoice;
import com.holonplatform.vaadin.flow.pdf.generator.InvoicePdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerationException;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.template.RenderContext;

/**
 * Default {@link InvoicePdfGenerator} implementation, backed by OpenPDF.
 *
 * <p>
 * Owns the whole OpenPDF lifecycle — writer, document open/close, font registration and the page
 * footer — so that templates only have to contribute content.
 *
 * @since 12.0.1
 */
public class DefaultInvoicePdfGenerator implements InvoicePdfGenerator {

	private static final Logger LOGGER = LoggerFactory.getLogger(DefaultInvoicePdfGenerator.class);

	/** Base point size the three faces are registered at; templates re-derive their own sizes. */
	private static final int BASE_FONT_SIZE = 10;

	private final TemplateRegistry registry;
	private final BarcodeService barcodes;
	private final float margin;

	/**
	 * Constructor.
	 * @param registry the template registry, not <code>null</code>
	 * @param barcodes the barcode service, may be <code>null</code> to suppress QR rendering
	 * @param margin the page margin in points, must not be negative
	 */
	public DefaultInvoicePdfGenerator(TemplateRegistry registry, BarcodeService barcodes, float margin) {
		this.registry = Objects.requireNonNull(registry, "Template registry must not be null");
		this.barcodes = barcodes;
		if (margin < 0) {
			throw new IllegalArgumentException("Page margin must not be negative, was " + margin);
		}
		this.margin = margin;
	}

	@Override
	public byte[] generate(Invoice invoice, TenantTheme theme, String templateId) {
		Objects.requireNonNull(invoice, "Invoice must not be null");
		Objects.requireNonNull(theme, "Tenant theme must not be null");

		InvoiceTemplate template = resolveTemplate(templateId);

		Document document = new Document(PageSize.A4, margin, margin, margin, margin);
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		RenderContext context = new RenderContext(invoice, fontsFor(theme),
				RenderContext.formatter(invoice.currency()), new PageFooter(theme), barcodes);

		boolean opened = false;
		try {
			PdfWriter writer = PdfWriter.getInstance(document, out);
			writer.setPageEvent(context.pageEvent());
			document.open();
			opened = true;
			template.render(document, invoice, theme, context);
			document.close();
			opened = false;
		} catch (Exception e) {
			// never hand back a truncated document: surface the failure to the caller
			PdfGenerationException failure = new PdfGenerationException("Failed to render invoice '"
					+ invoice.number() + "' with template '" + template.id() + "'", e);
			if (opened) {
				// closing a half-written document usually throws too; that must not mask the cause
				try {
					document.close();
				} catch (RuntimeException closeFailure) {
					failure.addSuppressed(closeFailure);
				}
			}
			throw failure;
		}
		return out.toByteArray();
	}

	private InvoiceTemplate resolveTemplate(String templateId) {
		return registry.resolve(templateId).orElseGet(() -> {
			if (templateId != null) {
				LOGGER.warn("Unknown invoice template id '{}', falling back to '{}'", templateId,
						TemplateRegistry.FALLBACK_TEMPLATE_ID);
			}
			return registry.resolve(TemplateRegistry.FALLBACK_TEMPLATE_ID)
					.orElseThrow(() -> new PdfGenerationException("No template registered for id '" + templateId
							+ "', and no fallback template '" + TemplateRegistry.FALLBACK_TEMPLATE_ID
							+ "' is registered either"));
		});
	}

	/**
	 * Builds the active typography for a theme, embedding the configured TTFs when available and
	 * falling back to the built-in Helvetica faces otherwise.
	 * @param theme the theme, not <code>null</code>
	 * @return the fonts to render with, never <code>null</code>
	 */
	public RenderContext.Fonts fontsFor(TenantTheme theme) {
		Objects.requireNonNull(theme, "Tenant theme must not be null");
		TenantTheme.FontPair pair = theme.fonts();
		BaseFont regular = loadBaseFont(pair == null ? null : pair.regularFont(), false);
		BaseFont bold = loadBaseFont(pair == null ? null : pair.boldFont(), true);
		return new RenderContext.Fonts(new Font(regular, BASE_FONT_SIZE),
				new Font(bold, BASE_FONT_SIZE, Font.BOLD), new Font(regular, BASE_FONT_SIZE, Font.ITALIC));
	}

	private static BaseFont loadBaseFont(String path, boolean bold) {
		if (path == null || path.isBlank()) {
			return builtinBaseFont(bold);
		}
		try {
			return BaseFont.createFont(path, BaseFont.WINANSI, BaseFont.EMBEDDED);
		} catch (Exception e) {
			LOGGER.warn("Could not load font '{}', falling back to Helvetica", path, e);
			return builtinBaseFont(bold);
		}
	}

	/*
	 * In OpenPDF 3.x, Font.HELVETICA is an int family code rather than a Font: the built-in
	 * standard faces have to be addressed by name on BaseFont.
	 */
	private static BaseFont builtinBaseFont(boolean bold) {
		try {
			return BaseFont.createFont(bold ? BaseFont.HELVETICA_BOLD : BaseFont.HELVETICA, BaseFont.WINANSI, false);
		} catch (Exception e) {
			throw new PdfGenerationException("The built-in Helvetica font could not be loaded", e);
		}
	}

	/**
	 * Centered "Page N · Company" footer stamped on every page.
	 */
	private static final class PageFooter extends PdfPageEventHelper {

		private final TenantTheme theme;

		PageFooter(TenantTheme theme) {
			this.theme = theme;
		}

		@Override
		public void onEndPage(PdfWriter writer, Document document) {
			try {
				Font small = new Font(Font.HELVETICA, 8, Font.NORMAL, theme.mutedColor());
				Phrase phrase = new Phrase("Page " + writer.getPageNumber() + " · " + theme.displayName(), small);
				float x = (document.right() - document.left()) / 2f + document.leftMargin();
				float y = document.bottomMargin() / 2f;
				ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER, phrase, x, y, 0);
			} catch (Exception e) {
				// the footer is decorative: a failure here must not void an otherwise valid document
				LOGGER.warn("Could not stamp the page footer on page {}", writer.getPageNumber(), e);
			}
		}
	}
}
