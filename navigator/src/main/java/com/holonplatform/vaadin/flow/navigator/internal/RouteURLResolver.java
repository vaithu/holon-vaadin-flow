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

import java.util.LinkedHashMap;
import java.util.Map;

import com.holonplatform.core.internal.utils.ObjectUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.internal.HasUrlParameterFormat;

/**
 * Resolves navigation target URLs, taking route templates (<code>:name</code> segments) into account.
 *
 * @since 12.0.1
 */
public final class RouteURLResolver {

	private RouteURLResolver() {
	}

	/**
	 * Resolve the URL of given navigation target.
	 * <p>
	 * When no route parameters are provided, the navigation target base URL is returned, ignoring any
	 * {@link com.vaadin.flow.router.HasUrlParameter} parameter. If the route template declares parameters, the URL is
	 * resolved without them, which is only possible when all of them are optional.
	 * </p>
	 * @param routeConfiguration The route configuration to use (not null)
	 * @param navigationTarget The navigation target class (not null)
	 * @param routeParameters The route template parameters (may be null)
	 * @return The navigation target URL
	 * @throws IllegalArgumentException If the navigation target is not a registered route, or if the URL cannot be
	 *         resolved using the given route parameters
	 */
	public static String resolve(RouteConfiguration routeConfiguration, Class<? extends Component> navigationTarget,
			RouteParameters routeParameters) {
		ObjectUtils.argumentNotNull(routeConfiguration, "RouteConfiguration must be not null");
		ObjectUtils.argumentNotNull(navigationTarget, "The navigation target class must be not null");
		final String base = routeConfiguration.getUrlBase(navigationTarget)
				.orElseThrow(() -> new IllegalArgumentException(
						"No route registered for target [" + navigationTarget.getName() + "]"));
		final boolean noParameters = routeParameters == null || routeParameters.getParameterNames().isEmpty();
		final String template = routeConfiguration.getTemplate(navigationTarget).orElse(base);
		final Map<String, Boolean> templateParameters = getTemplateParameters(template);
		if (noParameters && templateParameters.isEmpty()) {
			return base;
		}
		final RouteParameters parameters = noParameters ? RouteParameters.empty() : routeParameters;
		// Vaadin silently omits missing required parameters, producing a URL which does not match the route
		templateParameters.forEach((name, required) -> {
			if (required && !parameters.get(name).isPresent()) {
				throw new IllegalArgumentException("Cannot resolve the URL of navigation target ["
						+ navigationTarget.getName() + "] with route template [" + template
						+ "]: missing required route parameter [" + name + "]");
			}
		});
		try {
			return routeConfiguration.getUrl(navigationTarget, parameters);
		} catch (RuntimeException e) {
			throw new IllegalArgumentException("Cannot resolve the URL of navigation target ["
					+ navigationTarget.getName() + "] with route template [" + template + "] using route parameters "
					+ parameters, e);
		}
	}

	/**
	 * Get the parameters declared in given route template, ignoring the {@link com.vaadin.flow.router.HasUrlParameter}
	 * parameter.
	 * @param template The route template
	 * @return The parameter names, mapped to <code>true</code> if the parameter is required (neither optional nor
	 *         wildcard)
	 */
	private static Map<String, Boolean> getTemplateParameters(String template) {
		final Map<String, Boolean> parameters = new LinkedHashMap<>(4);
		for (String segment : template.split("/")) {
			if (segment.startsWith(":")) {
				int end = 1;
				while (end < segment.length() && "?*(".indexOf(segment.charAt(end)) < 0) {
					end++;
				}
				final String name = segment.substring(1, end);
				if (!HasUrlParameterFormat.PARAMETER_NAME.equals(name)) {
					final boolean optional = end < segment.length()
							&& (segment.charAt(end) == '?' || segment.charAt(end) == '*');
					parameters.put(name, !optional);
				}
			}
		}
		return parameters;
	}

}
