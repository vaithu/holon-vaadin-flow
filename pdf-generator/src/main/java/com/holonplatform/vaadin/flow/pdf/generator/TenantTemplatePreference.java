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

import java.io.Serializable;
import java.util.List;

import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

/**
 * Per-tenant control over which {@link InvoiceTemplate}s are selectable and which one is applied
 * by default.
 *
 * @param tenantId the owning tenant, not <code>null</code> and not blank
 * @param allowedTemplates the ordered ids the tenant may choose between; an empty list means every
 *        registered template is available
 * @param defaultTemplateId the tenant's default template id, which should appear in
 *        {@code allowedTemplates}; may be <code>null</code> to take the first available template
 *
 * @since 12.0.1
 */
public record TenantTemplatePreference(String tenantId, List<String> allowedTemplates, String defaultTemplateId)
		implements Serializable {

	public TenantTemplatePreference {
		if (tenantId == null || tenantId.isBlank()) {
			throw new IllegalArgumentException("Tenant id must not be null or blank");
		}
		allowedTemplates = (allowedTemplates == null) ? List.of() : List.copyOf(allowedTemplates);
	}

	/**
	 * Creates a preference that allows every registered template.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return an unrestricted preference with no explicit default
	 */
	public static TenantTemplatePreference unrestricted(String tenantId) {
		return new TenantTemplatePreference(tenantId, List.of(), null);
	}

	/**
	 * Gets whether a template is selectable by this tenant.
	 * @param templateId the template id to test, may be <code>null</code>
	 * @return <code>true</code> when the template is allowed
	 */
	public boolean allows(String templateId) {
		return allowedTemplates.isEmpty() || allowedTemplates.contains(templateId);
	}
}
