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
package com.holonplatform.vaadin.flow.navigator.internal;

import java.io.Serial;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.navigator.NavigationURLBuilder;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteParameters;

/**
 * Base {@link NavigationURLBuilder} implementation.
 * 
 * @param <B> Concrete builder type
 *
 * @since 5.2.0
 */
public abstract class AbstractNavigationURLBuilder<B extends NavigationURLBuilder<B>>
		implements NavigationURLBuilder<B> {

	@Serial
	private static final long serialVersionUID = -3867878041666781468L;

	protected final StringBuilder path;

	protected final Map<String, List<Object>> queryParameters = new HashMap<>(8);

	protected final Map<String, Object> routeParameters = new LinkedHashMap<>(4);

	protected boolean encodeQueryParameters = true;

	/**
	 * Resolves the navigation target base URL using the route parameters, <code>null</code> for path-based builders.
	 */
	private final SerializableFunction<RouteParameters, String> routeResolver;

	/**
	 * Constructor.
	 * @param path The navigation path
	 */
	public AbstractNavigationURLBuilder(String path) {
		super();
		this.path = new StringBuilder();
		if (path != null) {
			this.path.append(path);
		}
		this.routeResolver = null;
	}

	/**
	 * Constructor for builders bound to a navigation target, which supports route template parameters.
	 * <p>
	 * The navigation target base URL is resolved lazily, when the navigation path is requested, using the declared
	 * route parameters.
	 * </p>
	 * @param routeResolver The function to use to resolve the navigation target URL from the route parameters (not
	 *        null)
	 * @since 12.0.1
	 */
	protected AbstractNavigationURLBuilder(SerializableFunction<RouteParameters, String> routeResolver) {
		super();
		ObjectUtils.argumentNotNull(routeResolver, "Route resolver must be not null");
		this.path = new StringBuilder();
		this.routeResolver = routeResolver;
	}

	/**
	 * Get the actual builder.
	 * @return the actual builder
	 */
	protected abstract B getBuilder();

	/**
	 * Get the declared query parameters as a map of parameter names and values.
	 * @return The query parameters map
	 */
	protected Map<String, Object> getQueryParameters() {
		Map<String, Object> parameters = new HashMap<>(queryParameters.size());
		for (Entry<String, List<Object>> queryParameter : queryParameters.entrySet()) {
			if (queryParameter.getValue() != null && !queryParameter.getValue().isEmpty()) {
				parameters.put(queryParameter.getKey(),
						(queryParameter.getValue().size() == 1) ? queryParameter.getValue().get(0)
								: queryParameter.getValue());
			}
		}
		return parameters;
	}

	/**
	 * Get the declared route parameters, serialized as {@link RouteParameters}.
	 * @return The route parameters, empty if none
	 */
	protected RouteParameters getRouteParameters() {
		return NavigationParameterUtils.serializeRouteParameters(routeParameters);
	}

	/**
	 * Get the navigation path.
	 * <p>
	 * For builders bound to a navigation target, the path is composed by the navigation target URL, resolved using the
	 * declared route parameters, followed by any declared path parameter.
	 * </p>
	 * @return the navigation path
	 */
	protected String getPath() {
		if (routeResolver != null) {
			return routeResolver.apply(getRouteParameters()) + path;
		}
		return path.toString();
	}

	/**
	 * Get the {@link Location} using current path and query parameters.
	 * @return The location
	 */
	protected Location getLocation() {
		return getLocation(encodeQueryParameters);
	}

	/**
	 * Get the {@link Location} using current path and query parameters.
	 * @param encode Whether to URL-encode the query parameters
	 * @return The location
	 */
	protected Location getLocation(boolean encode) {
		final Map<String, List<String>> queryParameters = NavigationParameterUtils
				.serializeQueryParameters(getQueryParameters());
		return new Location(getPath(), new QueryParameters(
				encode ? NavigationParameterUtils.encodeParameters(queryParameters) : queryParameters));
	}

	/*
	 * (non-Javadoc)
	 * @see com.holonplatform.vaadin.flow.navigator.NavigationURLBuilder#withQueryParameter(java.lang.String,
	 * java.util.List)
	 */
	@Override
	public <T> B withQueryParameter(String name, List<T> values) {
		if (name == null || name.trim().equals("")) {
			throw new IllegalArgumentException("Parameter name must be nt null or blank");
		}
		if (values != null && !values.isEmpty()) {
			final List<Object> parameterValues = queryParameters.computeIfAbsent(name, n -> new LinkedList<>());
			values.stream().filter(v -> v != null).forEach(v -> parameterValues.add(v));
		}
		return getBuilder();
	}

	/*
	 * (non-Javadoc)
	 * @see com.holonplatform.vaadin.flow.navigator.NavigationURLBuilder#withPathParameter(java.lang.Object)
	 */
	@Override
	public <T> B withPathParameter(T pathParameter) {
		ObjectUtils.argumentNotNull(pathParameter, "Path parameter value must be not null");
		NavigationParameterUtils.serializePathParameters(Collections.singletonList(pathParameter)).forEach(p -> {
			path.append("/");
			path.append(p);
		});
		return getBuilder();
	}

	@Override
	public B withRouteParameter(String name, Object value) {
		if (name == null || name.trim().equals("")) {
			throw new IllegalArgumentException("Route parameter name must be not null or blank");
		}
		if (routeResolver == null) {
			throw new IllegalStateException(
					"Route parameters are only supported when building the URL of a navigation target class");
		}
		if (value == null) {
			routeParameters.remove(name);
		} else {
			routeParameters.put(name, value);
		}
		return getBuilder();
	}

	/*
	 * (non-Javadoc)
	 * @see com.holonplatform.vaadin.flow.navigator.NavigationURLBuilder#encodeQueryParameters(boolean)
	 */
	@Override
	public B encodeQueryParameters(boolean encode) {
		this.encodeQueryParameters = encode;
		return getBuilder();
	}

}