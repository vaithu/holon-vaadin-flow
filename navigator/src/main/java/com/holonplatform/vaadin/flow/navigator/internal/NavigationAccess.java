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

import java.util.Optional;
import java.util.Set;

import jakarta.servlet.ServletContext;

import com.holonplatform.auth.AuthContext;
import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfigurationRegistry;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.Router;
import com.vaadin.flow.server.VaadinContext;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServlet;
import com.vaadin.flow.server.VaadinServletService;

/**
 * Navigation targets access control support.
 *
 * @since 12.0.1
 */
public final class NavigationAccess {

	private NavigationAccess() {
	}

	/**
	 * Get the {@link NavigationTargetConfigurationRegistry} to use, checking if a servlet context bound registry is
	 * available or returning the default ClassLoader one.
	 * @return The {@link NavigationTargetConfigurationRegistry} to use
	 */
	public static NavigationTargetConfigurationRegistry getConfigurationRegistry() {
		return getServletContext().map(NavigationTargetConfigurationRegistry::servletContext)
				.orElseGet(NavigationTargetConfigurationRegistry::classLoader);
	}

	/**
	 * Get the {@link NavigationTargetConfiguration} of given navigation target class, using the current
	 * {@link VaadinService}.
	 * @param navigationTarget The navigation target class (not null)
	 * @return The navigation target configuration
	 */
	public static NavigationTargetConfiguration getConfiguration(Class<?> navigationTarget) {
		ObjectUtils.argumentNotNull(navigationTarget, "Navigation target class must be not null");
		final VaadinService service = VaadinService.getCurrent();
		final VaadinContext context = (service != null) ? service.getContext() : null;
		return getConfigurationRegistry().getConfiguration(navigationTarget, context);
	}

	/**
	 * Checks whether the given navigation target class is accessible by the current user, according to its security
	 * annotations and the current {@link AuthContext} authentication.
	 * <p>
	 * This check does not trigger any authentication attempt: only an authentication already available from the
	 * current {@link AuthContext} is taken into account.
	 * </p>
	 * @param navigationTarget The navigation target class (not null)
	 * @return <code>true</code> if the navigation target is accessible, <code>false</code> otherwise
	 */
	public static boolean isAccessible(Class<?> navigationTarget) {
		return isAccessible(getConfiguration(navigationTarget));
	}

	/**
	 * Checks whether a navigation target with given configuration is accessible by the current user.
	 * @param configuration The navigation target configuration (not null)
	 * @return <code>true</code> if the navigation target is accessible, <code>false</code> otherwise
	 */
	public static boolean isAccessible(NavigationTargetConfiguration configuration) {
		ObjectUtils.argumentNotNull(configuration, "Navigation target configuration must be not null");
		if (configuration.isAccessDenied()) {
			return false;
		}
		if (!configuration.isAuthenticationRequired()) {
			return true;
		}
		final AuthContext authContext = AuthContext.getCurrent().orElse(null);
		if (authContext == null || !authContext.getAuthentication().isPresent()) {
			return false;
		}
		final Set<String> roles = configuration.getAuthorization();
		return roles.isEmpty() || authContext.isPermittedAny(roles.toArray(new String[0]));
	}

	/**
	 * Checks whether the navigation target bound to given path is accessible by the current user.
	 * @param ui The UI to use to resolve the navigation target (not null)
	 * @param path The navigation path (not null)
	 * @return <code>true</code> if a navigation target is bound to given path and it is accessible,
	 *         <code>false</code> otherwise
	 */
	public static boolean isAccessible(UI ui, String path) {
		return resolveNavigationTarget(ui, path).map(NavigationAccess::isAccessible).orElse(false);
	}

	/**
	 * Resolve the navigation target class bound to given path.
	 * @param ui The UI to use to obtain the router (not null)
	 * @param path The navigation path, which may include query parameters (not null)
	 * @return Optional navigation target class
	 */
	public static Optional<Class<? extends Component>> resolveNavigationTarget(UI ui, String path) {
		ObjectUtils.argumentNotNull(ui, "UI must be not null");
		ObjectUtils.argumentNotNull(path, "Path must be not null");
		final Router router = ui.getInternals().getRouter();
		if (router == null) {
			return Optional.empty();
		}
		String routePath = path;
		final int queryIndex = routePath.indexOf('?');
		if (queryIndex > -1) {
			routePath = routePath.substring(0, queryIndex);
		}
		while (routePath.startsWith("/")) {
			routePath = routePath.substring(1);
		}
		return RouteConfiguration.forRegistry(router.getRegistry()).getRoute(routePath);
	}

	private static Optional<ServletContext> getServletContext() {
		final VaadinService service = VaadinService.getCurrent();
		if (service instanceof VaadinServletService) {
			final VaadinServlet servlet = ((VaadinServletService) service).getServlet();
			if (servlet != null) {
				return Optional.ofNullable(servlet.getServletContext());
			}
		}
		return Optional.empty();
	}

}
