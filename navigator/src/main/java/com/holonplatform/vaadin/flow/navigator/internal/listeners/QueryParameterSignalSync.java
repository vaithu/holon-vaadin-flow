/*
 * Copyright 2016-2018 Axioma srl.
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
package com.holonplatform.vaadin.flow.navigator.internal.listeners;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.holonplatform.vaadin.flow.navigator.NavigationParameterMapper;
import com.holonplatform.vaadin.flow.navigator.exceptions.InvalidNavigationParameterException;
import com.holonplatform.vaadin.flow.navigator.internal.NavigationParameterUtils;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.ParameterContainerType;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.QueryParameterDefinition;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;

import org.apache.commons.lang3.reflect.FieldUtils;

/**
 * Keeps the {@link ValueSignal} type query parameters of a navigation target instance in sync with the browser URL:
 * each signal value change replaces the current history entry with the updated query string.
 *
 * @since 12.0.1
 */
final class QueryParameterSignalSync implements Serializable {

	@Serial
	private static final long serialVersionUID = 2316094180376658472L;

	private final Component navigationTarget;
	private final List<QueryParameterDefinition> definitions;

	private Location location;
	private String lastLocation;
	private Registration registration;

	private QueryParameterSignalSync(Component navigationTarget, List<QueryParameterDefinition> definitions) {
		this.navigationTarget = navigationTarget;
		this.definitions = definitions;
	}

	/**
	 * Get the signal parameter definitions of given configuration.
	 * @param configuration The navigation target configuration
	 * @return The signal query parameter definitions, empty if none
	 */
	static List<QueryParameterDefinition> getSignalParameters(NavigationTargetConfiguration configuration) {
		return configuration.getQueryParameters().values().stream()
				.filter(d -> ParameterContainerType.SIGNAL == d.getParameterContainerType()).toList();
	}

	/**
	 * Get or create the signal sync for given navigation target, and set the current location. Must be invoked before
	 * setting the signal values from the URL.
	 * @param navigationTarget The navigation target instance
	 * @param configuration The navigation target configuration
	 * @param location The current location
	 */
	static void prepare(Component navigationTarget, NavigationTargetConfiguration configuration, Location location) {
		final List<QueryParameterDefinition> definitions = getSignalParameters(configuration);
		if (definitions.isEmpty()) {
			return;
		}
		QueryParameterSignalSync sync = ComponentUtil.getData(navigationTarget, QueryParameterSignalSync.class);
		if (sync == null) {
			sync = new QueryParameterSignalSync(navigationTarget, definitions);
			ComponentUtil.setData(navigationTarget, QueryParameterSignalSync.class, sync);
		}
		sync.location = location;
		sync.lastLocation = location.getPathWithQueryParameters();
	}

	/**
	 * Activate the URL synchronization for given navigation target, if not already active. Must be invoked after
	 * setting the signal values from the URL.
	 * @param navigationTarget The navigation target instance
	 */
	static void activate(Component navigationTarget) {
		final QueryParameterSignalSync sync = ComponentUtil.getData(navigationTarget, QueryParameterSignalSync.class);
		if (sync != null && sync.registration == null) {
			sync.registration = Signal.effect(navigationTarget, context -> sync.update());
		}
	}

	/**
	 * Read the signal values and update the URL if changed.
	 */
	private void update() {
		final Map<String, List<String>> parameters = new LinkedHashMap<>(
				(location != null) ? location.getQueryParameters().getParameters() : Map.of());
		for (QueryParameterDefinition definition : definitions) {
			final Object value = getSignal(definition).get();
			final Object defaultValue = definition.getDefaultValue().orElse(null);
			if (value == null || Objects.equals(value, defaultValue)) {
				parameters.remove(definition.getName());
			} else {
				final List<String> serialized = NavigationParameterMapper.get().serialize(value);
				parameters.put(definition.getName(), NavigationParameterUtils.encodeParameterValues(serialized));
			}
		}
		if (location == null) {
			return;
		}
		final Location updated = new Location(location.getPath(), new QueryParameters(parameters));
		final String updatedLocation = updated.getPathWithQueryParameters();
		if (!updatedLocation.equals(lastLocation)) {
			lastLocation = updatedLocation;
			navigationTarget.getUI().ifPresent(ui -> ui.getPage().getHistory().replaceState(null, updated));
		}
	}

	/**
	 * Get the signal bound to given parameter definition.
	 * @param definition The parameter definition
	 * @return The signal
	 */
	private ValueSignal<?> getSignal(QueryParameterDefinition definition) {
		try {
			final ValueSignal<?> signal = (ValueSignal<?>) FieldUtils.readField(definition.getField(), navigationTarget,
					true);
			if (signal == null) {
				throw new InvalidNavigationParameterException(
						"The signal of query parameter [" + definition.getName() + "] is null");
			}
			return signal;
		} catch (IllegalAccessException e) {
			throw new InvalidNavigationParameterException(
					"Failed to read the signal of query parameter [" + definition.getName() + "]", e);
		}
	}

}
