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

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.holonplatform.vaadin.flow.pdf.generator.internal.DefaultTemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.template.BoldBand;
import com.holonplatform.vaadin.flow.pdf.generator.template.ClassicCentered;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;
import com.holonplatform.vaadin.flow.pdf.generator.template.MinimalMono;
import com.holonplatform.vaadin.flow.pdf.generator.template.ModernAccent;

/**
 * An immutable, id-keyed collection of the {@link InvoiceTemplate}s available to an application,
 * with optional per-tenant filtering.
 *
 * <p>
 * This module carries no dependency injection container: build a registry explicitly through
 * {@link #of(Collection)}, or start from the four bundled layouts with {@link #ofDefaults()}. In a
 * Spring application, declare the registry as a bean from the collected {@code InvoiceTemplate}
 * beans.
 *
 * @since 12.0.1
 */
public interface TemplateRegistry {

	/** Id of the layout used when a requested template id cannot be resolved. */
	String FALLBACK_TEMPLATE_ID = ModernAccent.TEMPLATE_ID;

	/**
	 * Gets every registered template, in registration order.
	 * @return the registered templates, never <code>null</code>
	 */
	Collection<InvoiceTemplate> all();

	/**
	 * Gets the templates a tenant is allowed to use, in the order declared by the preference.
	 * <p>
	 * Falls back to {@link #all()} when the preference is <code>null</code>, carries no allow-list,
	 * or references no registered template.
	 * @param preference the tenant preference, may be <code>null</code>
	 * @return the allowed templates, never <code>null</code> and never empty unless the registry is
	 *         empty
	 */
	Collection<InvoiceTemplate> forTenant(TenantTemplatePreference preference);

	/**
	 * Looks a template up by id.
	 * @param id the template id, may be <code>null</code>
	 * @return the template, or an empty Optional when the id is <code>null</code> or unknown
	 */
	Optional<InvoiceTemplate> resolve(String id);

	/**
	 * Creates a registry from the given templates.
	 * @param templates the templates to register, not <code>null</code>
	 * @return a new immutable registry
	 * @throws IllegalArgumentException if two templates declare the same id
	 */
	static TemplateRegistry of(Collection<? extends InvoiceTemplate> templates) {
		return new DefaultTemplateRegistry(templates);
	}

	/**
	 * Creates a registry from the given templates.
	 * @param templates the templates to register, not <code>null</code>
	 * @return a new immutable registry
	 * @throws IllegalArgumentException if two templates declare the same id
	 */
	static TemplateRegistry of(InvoiceTemplate... templates) {
		return new DefaultTemplateRegistry(List.of(templates));
	}

	/**
	 * Creates a registry holding the four layouts bundled with this module: {@code modern},
	 * {@code classic}, {@code bold} and {@code minimal}.
	 * @return a new immutable registry
	 */
	static TemplateRegistry ofDefaults() {
		return of(new ModernAccent(), new ClassicCentered(), new BoldBand(), new MinimalMono());
	}
}
