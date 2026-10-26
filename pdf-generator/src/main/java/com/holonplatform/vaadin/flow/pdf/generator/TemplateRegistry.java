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

/**
 * An immutable, id-keyed collection of the {@link PdfTemplate}s available to an application, with
 * optional per-tenant filtering.
 *
 * <p>
 * This module carries no dependency injection container: build a registry explicitly through
 * {@link #of(Collection)}. In a Spring application, declare the registry as a bean built from the
 * collected template beans. Domain modules typically ship a ready registry of their own layouts,
 * such as {@link com.holonplatform.vaadin.flow.pdf.generator.invoice.InvoicePdf#templates()}.
 *
 * @param <T> the document model type
 *
 * @since 12.0.1
 */
public interface TemplateRegistry<T> {

	/**
	 * Gets every registered template, in registration order.
	 * @return the registered templates, never <code>null</code>
	 */
	Collection<PdfTemplate<T>> all();

	/**
	 * Gets the templates a tenant is allowed to use, in the order declared by the preference.
	 * <p>
	 * Falls back to {@link #all()} when the preference is <code>null</code>, carries no allow-list,
	 * or references no registered template.
	 * @param preference the tenant preference, may be <code>null</code>
	 * @return the allowed templates, never <code>null</code> and never empty unless the registry is
	 *         empty
	 */
	Collection<PdfTemplate<T>> forTenant(TenantTemplatePreference preference);

	/**
	 * Looks a template up by id.
	 * @param id the template id, may be <code>null</code>
	 * @return the template, or an empty Optional when the id is <code>null</code> or unknown
	 */
	Optional<PdfTemplate<T>> resolve(String id);

	/**
	 * Gets the template used when a requested id cannot be resolved, i.e. the first registered one.
	 * @return the fallback template, or an empty Optional when the registry is empty
	 */
	Optional<PdfTemplate<T>> fallback();

	/**
	 * Resolves the template to use for a tenant: their preferred layout when it is both registered
	 * and allowed, otherwise the first layout they are allowed to use.
	 * @param preference the tenant preference, may be <code>null</code>
	 * @return the template to render with, or an empty Optional when the registry is empty
	 */
	default Optional<PdfTemplate<T>> forPreference(TenantTemplatePreference preference) {
		Collection<PdfTemplate<T>> allowed = forTenant(preference);
		if (allowed.isEmpty()) {
			return Optional.empty();
		}
		String preferred = (preference == null) ? null : preference.defaultTemplateId();
		return allowed.stream().filter(t -> t.id().equals(preferred)).findFirst()
				.or(() -> allowed.stream().findFirst());
	}

	/**
	 * Creates a registry from the given templates.
	 * @param <T> the document model type
	 * @param templates the templates to register, not <code>null</code>
	 * @return a new immutable registry
	 * @throws IllegalArgumentException if two templates declare the same id
	 */
	static <T> TemplateRegistry<T> of(Collection<? extends PdfTemplate<T>> templates) {
		return new DefaultTemplateRegistry<>(templates);
	}

	/**
	 * Creates a registry from the given templates.
	 * @param <T> the document model type
	 * @param templates the templates to register, not <code>null</code>
	 * @return a new immutable registry
	 * @throws IllegalArgumentException if two templates declare the same id
	 */
	@SafeVarargs
	static <T> TemplateRegistry<T> of(PdfTemplate<T>... templates) {
		return new DefaultTemplateRegistry<>(List.of(templates));
	}
}
