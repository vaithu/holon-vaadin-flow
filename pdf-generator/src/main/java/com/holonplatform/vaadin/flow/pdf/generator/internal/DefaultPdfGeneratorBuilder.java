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

import java.util.Objects;
import java.util.function.Function;

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.PdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;

/**
 * Default {@link PdfGenerator.Builder} implementation.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public class DefaultPdfGeneratorBuilder<T> implements PdfGenerator.Builder<T> {

	/** 15 points ≈ 5.3 mm, a conservative A4 business-document margin. */
	public static final float DEFAULT_MARGIN = 15f;

	private TemplateRegistry<T> registry;
	private BarcodeService barcodes = BarcodeService.get();
	private TenantThemeService themes;
	private Function<T, String> currencyCode;
	private float margin = DEFAULT_MARGIN;

	@Override
	public PdfGenerator.Builder<T> registry(TemplateRegistry<T> registry) {
		this.registry = Objects.requireNonNull(registry, "Template registry must not be null");
		return this;
	}

	@Override
	public PdfGenerator.Builder<T> barcodes(BarcodeService barcodes) {
		this.barcodes = barcodes;
		return this;
	}

	@Override
	public PdfGenerator.Builder<T> themes(TenantThemeService themes) {
		this.themes = Objects.requireNonNull(themes, "Tenant theme service must not be null");
		return this;
	}

	@Override
	public PdfGenerator.Builder<T> currency(Function<T, String> currencyCode) {
		this.currencyCode = Objects.requireNonNull(currencyCode, "Currency code function must not be null");
		return this;
	}

	@Override
	public PdfGenerator.Builder<T> margin(float margin) {
		this.margin = margin;
		return this;
	}

	@Override
	public PdfGenerator<T> build() {
		if (registry == null) {
			throw new IllegalStateException("A template registry must be set through registry(...)");
		}
		return new DefaultPdfGenerator<>(registry, barcodes, themes, currencyCode, margin);
	}
}
