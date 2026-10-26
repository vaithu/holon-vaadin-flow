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

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.holonplatform.vaadin.flow.pdf.generator.TemplateRegistry;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTemplatePreference;
import com.holonplatform.vaadin.flow.pdf.generator.PdfTemplate;

/**
 * Default immutable {@link TemplateRegistry} implementation.
 *
 * @since 12.0.1
 */
public class DefaultTemplateRegistry<T> implements TemplateRegistry<T> {

	private final Map<String, PdfTemplate<T>> byId;

	/**
	 * Constructor.
	 * @param templates the templates to register, not <code>null</code>
	 * @throws IllegalArgumentException if two templates declare the same id
	 */
	public DefaultTemplateRegistry(Collection<? extends PdfTemplate<T>> templates) {
		Objects.requireNonNull(templates, "Templates must not be null");
		Map<String, PdfTemplate<T>> registered = new LinkedHashMap<>();
		for (PdfTemplate<T> template : templates) {
			String id = template.id();
			if (id == null || id.isBlank()) {
				throw new IllegalArgumentException(
						"Template " + template.getClass().getName() + " declares a null or blank id");
			}
			PdfTemplate<T> previous = registered.put(id, template);
			if (previous != null) {
				throw new IllegalArgumentException("Duplicate template id '" + id + "' registered by both "
						+ previous.getClass().getName() + " and " + template.getClass().getName());
			}
		}
		// LinkedHashMap keeps registration order; Map.copyOf would not
		this.byId = java.util.Collections.unmodifiableMap(registered);
	}

	@Override
	public Collection<PdfTemplate<T>> all() {
		return byId.values();
	}

	@Override
	public Collection<PdfTemplate<T>> forTenant(TenantTemplatePreference preference) {
		if (preference == null || preference.allowedTemplates().isEmpty()) {
			return all();
		}
		List<PdfTemplate<T>> allowed = preference.allowedTemplates().stream().map(byId::get).filter(Objects::nonNull)
				.toList();
		// an allow-list that resolves to nothing would leave the caller with no way to render
		return allowed.isEmpty() ? all() : allowed;
	}

	@Override
	public Optional<PdfTemplate<T>> resolve(String id) {
		return (id == null) ? Optional.empty() : Optional.ofNullable(byId.get(id));
	}

	@Override
	public Optional<PdfTemplate<T>> fallback() {
		return byId.values().stream().findFirst();
	}
}
