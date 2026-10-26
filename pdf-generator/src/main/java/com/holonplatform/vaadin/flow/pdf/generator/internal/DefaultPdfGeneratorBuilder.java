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

import com.holonplatform.vaadin.flow.pdf.generator.BarcodeService;
import com.holonplatform.vaadin.flow.pdf.generator.InvoicePdfGenerator;
import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;

/**
 * Default {@link InvoicePdfGenerator.Builder} implementation.
 *
 * @since 12.0.1
 */
public class DefaultInvoicePdfGeneratorBuilder implements InvoicePdfGenerator.Builder {

	/** 15 points ≈ 5.3 mm, a conservative A4 business-document margin. */
	private static final float DEFAULT_MARGIN = 15f;

	private TemplateRegistry registry;
	private BarcodeService barcodes = BarcodeService.get();
	private float margin = DEFAULT_MARGIN;

	@Override
	public InvoicePdfGenerator.Builder registry(TemplateRegistry registry) {
		this.registry = Objects.requireNonNull(registry, "Template registry must not be null");
		return this;
	}

	@Override
	public InvoicePdfGenerator.Builder barcodes(BarcodeService barcodes) {
		this.barcodes = barcodes;
		return this;
	}

	@Override
	public InvoicePdfGenerator.Builder margin(float margin) {
		this.margin = margin;
		return this;
	}

	@Override
	public InvoicePdfGenerator build() {
		return new DefaultInvoicePdfGenerator((registry != null) ? registry : TemplateRegistry.ofDefaults(), barcodes,
				margin);
	}
}
