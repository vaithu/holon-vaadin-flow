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

import java.util.List;
import java.util.Optional;

import com.holonplatform.vaadin.flow.pdf.generator.internal.InMemoryTenantThemeService;
import com.holonplatform.vaadin.flow.pdf.generator.template.InvoiceTemplate;

/**
 * Resolves the {@link TenantTheme} and the {@link TenantTemplatePreference} that apply to a given
 * tenant, and exposes the templates a tenant may choose between.
 *
 * <p>
 * {@link #inMemory(TemplateRegistry)} returns a volatile implementation suitable for demos and
 * tests. Back a production application with JPA, a configuration server or whatever store already
 * owns tenant data by implementing this interface directly.
 *
 * @since 12.0.1
 */
public interface TenantThemeService {

	/**
	 * Gets the theme to apply for a tenant, falling back to {@link TenantTheme#defaultTheme(String)}
	 * when none is registered.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return the tenant theme, never <code>null</code>
	 */
	TenantTheme forTenant(String tenantId);

	/**
	 * Registers or replaces the theme for a tenant.
	 * @param theme the theme to store, not <code>null</code>
	 */
	void save(TenantTheme theme);

	/**
	 * Gets the template preference for a tenant, falling back to an unrestricted preference when
	 * none is registered.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return the preference, never <code>null</code>
	 */
	TenantTemplatePreference templatePreference(String tenantId);

	/**
	 * Registers or replaces the template preference for a tenant.
	 * @param preference the preference to store, not <code>null</code>
	 */
	void saveTemplatePreference(TenantTemplatePreference preference);

	/**
	 * Gets the templates a tenant may choose between, honouring their allow-list.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return the available templates, never <code>null</code>
	 */
	List<InvoiceTemplate> templatesFor(String tenantId);

	/**
	 * Gets a tenant's default template.
	 * @param tenantId the tenant id, not <code>null</code>
	 * @return the default template, or an empty Optional when no template is registered at all
	 */
	Optional<InvoiceTemplate> defaultTemplateFor(String tenantId);

	/**
	 * Creates a volatile, thread-safe in-memory implementation holding no tenants.
	 * @param registry the template registry to resolve preferences against, not <code>null</code>
	 * @return a new in-memory service
	 */
	static TenantThemeService inMemory(TemplateRegistry registry) {
		return new InMemoryTenantThemeService(registry);
	}
}
