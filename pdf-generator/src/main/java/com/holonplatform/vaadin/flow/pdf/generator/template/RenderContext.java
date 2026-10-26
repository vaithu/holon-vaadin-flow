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

import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;
import java.util.Objects;

import org.openpdf.text.Font;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;

/**
 * The per-render state handed to a {@link com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate}:
 * the model being rendered, the tenant branding, the active typography, a money formatter and the
 * barcode service.
 *
 * <p>
 * Everything here is prepared by the core generator, so a template never has to load a font,
 * resolve a currency or build a QR encoder itself.
 *
 * @param <T> the document model type
 *
 * @param model the model being rendered, not <code>null</code>
 * @param theme the tenant branding to apply, not <code>null</code>
 * @param fonts the active typography, not <code>null</code>
 * @param currency the money formatter for this document, not <code>null</code>
 * @param barcodes the barcode service used for payment QR codes, may be <code>null</code> to
 *        suppress QR rendering
 *
 * @since 12.0.1
 */
public record RenderContext<T>(T model, TenantTheme theme, Fonts fonts, NumberFormat currency,
		BarcodeService barcodes) {

	public RenderContext {
		Objects.requireNonNull(model, "Model must not be null");
		Objects.requireNonNull(theme, "Tenant theme must not be null");
		Objects.requireNonNull(fonts, "Fonts must not be null");
		Objects.requireNonNull(currency, "Currency formatter must not be null");
	}

	/**
	 * The three font faces a template draws with. Each accessor derives a new {@link Font} at the
	 * requested size from the same underlying {@code BaseFont}.
	 *
	 * @param regular the regular face, not <code>null</code>
	 * @param bold the bold face, not <code>null</code>
	 * @param italic the italic face, not <code>null</code>
	 */
	public record Fonts(Font regular, Font bold, Font italic) {

		public Fonts {
			Objects.requireNonNull(regular, "Regular font must not be null");
			Objects.requireNonNull(bold, "Bold font must not be null");
			Objects.requireNonNull(italic, "Italic font must not be null");
		}

		/**
		 * Gets the regular face at the given size.
		 * @param size the point size
		 * @return a new font
		 */
		public Font regular(int size) {
			return new Font(regular.getBaseFont(), size);
		}

		/**
		 * Gets the regular face at the given size and style.
		 * @param size the point size
		 * @param style the OpenPDF font style constant
		 * @return a new font
		 */
		public Font regular(int size, int style) {
			return new Font(regular.getBaseFont(), size, style);
		}

		/**
		 * Gets the bold face at the given size.
		 * @param size the point size
		 * @return a new font
		 */
		public Font bold(int size) {
			return new Font(bold.getBaseFont(), size, Font.BOLD);
		}

		/**
		 * Gets the bold face at the given size and style.
		 * @param size the point size
		 * @param style the OpenPDF font style constant
		 * @return a new font
		 */
		public Font bold(int size, int style) {
			return new Font(bold.getBaseFont(), size, style);
		}

		/**
		 * Gets the italic face at the given size.
		 * @param size the point size
		 * @return a new font
		 */
		public Font italic(int size) {
			return new Font(italic.getBaseFont(), size, Font.ITALIC);
		}
	}

	/**
	 * Creates a currency formatter for the given ISO 4217 code, falling back to a plain decimal
	 * format when the code is not recognised.
	 * @param code the ISO 4217 currency code, may be <code>null</code>
	 * @return a number format, never <code>null</code>
	 */
	public static NumberFormat formatter(String code) {
		NumberFormat format = NumberFormat.getCurrencyInstance(Locale.US);
		if (code == null || code.isBlank()) {
			return NumberFormat.getNumberInstance(Locale.US);
		}
		try {
			format.setCurrency(Currency.getInstance(code));
			return format;
		} catch (IllegalArgumentException e) {
			return NumberFormat.getNumberInstance(Locale.US);
		}
	}

	/**
	 * Formats a monetary amount with this document's currency.
	 * @param amount the amount to format, not <code>null</code>
	 * @return the formatted amount, never <code>null</code>
	 */
	public String money(java.math.BigDecimal amount) {
		return currency.format(amount);
	}
}
