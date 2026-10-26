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

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.holonplatform.vaadin.flow.pdf.generator.TenantTemplatePreference;
import com.holonplatform.vaadin.flow.pdf.generator.TenantTheme;
import com.holonplatform.vaadin.flow.pdf.generator.TenantThemeService;

/**
 * Volatile, thread-safe in-memory {@link TenantThemeService}, intended for demos and tests.
 *
 * @since 12.0.1
 */
public class InMemoryTenantThemeService implements TenantThemeService {

	private final Map<String, TenantTheme> themes = new ConcurrentHashMap<>();
	private final Map<String, TenantTemplatePreference> preferences = new ConcurrentHashMap<>();

	@Override
	public TenantTheme forTenant(String tenantId) {
		Objects.requireNonNull(tenantId, "Tenant id must not be null");
		return themes.getOrDefault(tenantId, TenantTheme.defaultTheme(tenantId));
	}

	@Override
	public void save(TenantTheme theme) {
		Objects.requireNonNull(theme, "Tenant theme must not be null");
		themes.put(theme.tenantId(), theme);
	}

	@Override
	public TenantTemplatePreference templatePreference(String tenantId) {
		Objects.requireNonNull(tenantId, "Tenant id must not be null");
		return preferences.getOrDefault(tenantId, TenantTemplatePreference.unrestricted(tenantId));
	}

	@Override
	public void saveTemplatePreference(TenantTemplatePreference preference) {
		Objects.requireNonNull(preference, "Template preference must not be null");
		preferences.put(preference.tenantId(), preference);
	}
}
