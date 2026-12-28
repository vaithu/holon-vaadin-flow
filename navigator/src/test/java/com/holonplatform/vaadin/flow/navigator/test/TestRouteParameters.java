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
package com.holonplatform.vaadin.flow.navigator.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.holonplatform.vaadin.flow.navigator.NavigationLink;
import com.holonplatform.vaadin.flow.navigator.Navigator;
import com.holonplatform.vaadin.flow.navigator.exceptions.InvalidNavigationParameterException;
import com.holonplatform.vaadin.flow.navigator.exceptions.NavigationTargetConfigurationException;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetAfterNavigationListener;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetBeforeEnterListener;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteDefaultView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteFilesView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteInvalidView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteOrderView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteRequiredView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteTextView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteUrlParameterView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.internal.UIInternals;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.Router;
import com.vaadin.flow.server.VaadinContext;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.startup.ApplicationConfiguration;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;

/**
 * Route template parameters support tests.
 */
public class TestRouteParameters {

	private VaadinContext context;
	private VaadinService service;
	private Router router;
	private UI ui;
	private Navigator navigator;

	@SuppressWarnings("serial")
	@BeforeEach
	void setup() {
		context = new MapVaadinContext();
		service = mock(VaadinService.class);
		when(service.getContext()).thenReturn(context);
		final DeploymentConfiguration deploymentConfiguration = mock(DeploymentConfiguration.class);
		when(deploymentConfiguration.isProductionMode()).thenReturn(true);
		when(service.getDeploymentConfiguration()).thenReturn(deploymentConfiguration);
		final ApplicationConfiguration applicationConfiguration = mock(ApplicationConfiguration.class);
		when(applicationConfiguration.isProductionMode()).thenReturn(true);
		context.setAttribute(ApplicationConfiguration.class, applicationConfiguration);
		CurrentInstance.set(VaadinService.class, service);

		final ApplicationRouteRegistry registry = new ApplicationRouteRegistry(context) {
		};
		final RouteConfiguration routes = RouteConfiguration.forRegistry(registry);
		Arrays.asList(RouteOrderView.class, RouteFilesView.class, RouteDefaultView.class, RouteRequiredView.class,
				RouteTextView.class, RouteUrlParameterView.class).forEach(routes::setAnnotatedRoute);
		router = new Router(registry);
		when(service.getRouter()).thenReturn(router);

		ui = mock(UI.class);
		final UIInternals internals = mock(UIInternals.class);
		when(ui.getInternals()).thenReturn(internals);
		when(internals.getRouter()).thenReturn(router);
		navigator = Navigator.create(ui);
	}

	@AfterEach
	void cleanup() {
		CurrentInstance.clearAll();
	}

	@Test
	void testNavigatorUrls() {
		assertEquals("rt/order/42", navigator.getUrl(RouteOrderView.class, new RouteParameters("orderId", "42")));
		assertEquals("rt/order/42/lines",
				navigator.getUrl(RouteOrderView.class, new RouteParameters(Map.of("orderId", "42", "tab", "lines"))));
		assertEquals("rt/default", navigator.getUrl(RouteDefaultView.class));
		assertEquals("rt/default", navigator.getUrl(RouteDefaultView.class, RouteParameters.empty()));
		assertThrows(IllegalArgumentException.class, () -> navigator.getUrl(RouteOrderView.class));
		assertThrows(IllegalArgumentException.class, () -> navigator.getUrl(RouteInvalidView.class));

		assertEquals("rt/legacy", navigator.getUrl(RouteUrlParameterView.class));
	}

	@Test
	void testNavigateTo() {
		navigator.navigateTo(RouteOrderView.class, new RouteParameters("orderId", "5"),
				Collections.singletonMap("q", "test"));
		verify(ui).navigate(eq("rt/order/5"), any(QueryParameters.class));

		navigator.navigateTo(RouteOrderView.class, new RouteParameters(Map.of("orderId", "6", "tab", "x")));
		verify(ui).navigate(eq("rt/order/6/x"), any(QueryParameters.class));
	}

	@Test
	void testNavigationBuilder() {
		assertEquals("rt/order/42/lines?q=x", navigator.navigation(RouteOrderView.class)
				.withRouteParameter("orderId", 42L).withRouteParameter("tab", "lines").withQueryParameter("q", "x")
				.asLocationURL());
		assertEquals("rt/order/42", navigator.navigation(RouteOrderView.class).withRouteParameter("orderId", 42L)
				.withRouteParameter("tab", "lines").withRouteParameter("tab", null).asLocationURL());
		assertEquals("rt/files/a/b",
				navigator.navigation(RouteFilesView.class).withRouteParameter("path", List.of("a", "b"))
						.asLocationURL());
		assertEquals("rt/files", navigator.navigation(RouteFilesView.class).asLocationURL());
		assertEquals("rt/text/a%20b%2Fc", navigator.navigation(RouteTextView.class)
				.withRouteParameter("value", "a b/c").asLocationURL());

		assertThrows(IllegalStateException.class,
				() -> navigator.navigation("rt/order/1").withRouteParameter("orderId", 1));
		assertThrows(IllegalArgumentException.class,
				() -> navigator.navigation(RouteOrderView.class).withRouteParameter(" ", 1));
		assertThrows(IllegalArgumentException.class,
				() -> navigator.navigation(RouteOrderView.class).asLocationURL());

		navigator.navigation(RouteOrderView.class).withRouteParameter("orderId", 9L).withRouteParameter("tab", "info")
				.navigate();
		verify(ui).navigate(eq("rt/order/9/info"), any(QueryParameters.class));
	}

	@Test
	void testNavigationLink() {
		assertEquals("rt/order/3?q=y", href(NavigationLink.builder(RouteOrderView.class, router)
				.withRouteParameter("orderId", 3L).withQueryParameter("q", "y").build()));
		assertEquals("rt/default", href(NavigationLink.builder(RouteDefaultView.class, router).build()));
		assertEquals("rt/default/abc", href(
				NavigationLink.builder(RouteDefaultView.class, router).withRouteParameter("code", "abc").build()));
		assertThrows(IllegalArgumentException.class, () -> NavigationLink.builder(RouteInvalidView.class, router));
	}

	@Test
	void testConfiguration() {
		final NavigationTargetConfiguration configuration = NavigationTargetConfiguration
				.create(RouteOrderView.class, context);
		assertEquals(2, configuration.getRouteParameters().size());
		assertTrue(configuration.getRouteParameters().containsKey("orderId"));
		assertTrue(configuration.getRouteParameters().containsKey("tab"));
		assertEquals(1, configuration.getQueryParameters().size());

		final NavigationTargetConfigurationException e = assertThrows(NavigationTargetConfigurationException.class,
				() -> NavigationTargetConfiguration.create(RouteInvalidView.class, context));
		assertTrue(e.getMessage().contains("missing"), e.getMessage());
	}

	@Test
	void testInjection() {
		final RouteOrderView order = new RouteOrderView();
		afterNavigation(order, "rt/order/42/lines?q=abc", new RouteParameters(Map.of("orderId", "42", "tab", "lines")));
		assertEquals(Long.valueOf(42), order.getOrderId());
		assertEquals("lines", order.getTab().orElse(null));
		assertEquals("abc", order.getQ());

		afterNavigation(order, "rt/order/7", new RouteParameters("orderId", "7"));
		assertEquals(Long.valueOf(7), order.getOrderId());
		assertFalse(order.getTab().isPresent());
		assertNull(order.getQ());

		final RouteFilesView files = new RouteFilesView();
		afterNavigation(files, "rt/files/a/b%20c", new RouteParameters("path", "a/b%20c"));
		assertEquals(Arrays.asList("a", "b c"), files.getPath());
		afterNavigation(files, "rt/files", RouteParameters.empty());
		assertTrue(files.getPath() == null || files.getPath().isEmpty());

		final RouteDefaultView defaults = new RouteDefaultView();
		afterNavigation(defaults, "rt/default", RouteParameters.empty());
		assertEquals("none", defaults.getCode());
		afterNavigation(defaults, "rt/default/abc", new RouteParameters("code", "abc"));
		assertEquals("abc", defaults.getCode());

		final RouteTextView text = new RouteTextView();
		afterNavigation(text, "rt/text/a%20b%2Fc%2B", new RouteParameters("value", "a%20b%2Fc%2B"));
		assertEquals("a b/c+", text.getValue());
		afterNavigation(text, "rt/text/a+b", new RouteParameters("value", "a+b"));
		assertEquals("a+b", text.getValue());
	}

	@Test
	void testRequiredRouteParameter() {
		BeforeEnterEvent event = beforeEnter(RouteRequiredView.class, "rt/required", RouteParameters.empty());
		final ArgumentCaptor<Exception> exception = ArgumentCaptor.forClass(Exception.class);
		verify(event).rerouteToError(exception.capture(), anyString());
		assertInstanceOf(InvalidNavigationParameterException.class, exception.getValue());

		event = beforeEnter(RouteRequiredView.class, "rt/required/abc", new RouteParameters("code", "abc"));
		verify(event, never()).rerouteToError(any(Exception.class), anyString());

		event = beforeEnter(RouteDefaultView.class, "rt/default", RouteParameters.empty());
		verify(event, never()).rerouteToError(any(Exception.class), anyString());
	}

	private static String href(NavigationLink link) {
		return link.getComponent().getElement().getAttribute("href");
	}

	private static void afterNavigation(HasElement target, String location, RouteParameters routeParameters) {
		final AfterNavigationEvent event = mock(AfterNavigationEvent.class);
		when(event.getActiveChain()).thenReturn(Collections.singletonList(target));
		when(event.getLocation()).thenReturn(new Location(location));
		when(event.getRouteParameters()).thenReturn(routeParameters);
		new DefaultNavigationTargetAfterNavigationListener().afterNavigation(event);
	}

	private static BeforeEnterEvent beforeEnter(Class<? extends Component> target, String location,
			RouteParameters routeParameters) {
		final BeforeEnterEvent event = mock(BeforeEnterEvent.class);
		when(event.getNavigationTarget()).thenAnswer(i -> target);
		when(event.getLocation()).thenReturn(new Location(location));
		when(event.getRouteParameters()).thenReturn(routeParameters);
		new DefaultNavigationTargetBeforeEnterListener().beforeEnter(event);
		return event;
	}

	@SuppressWarnings("serial")
	static class MapVaadinContext implements VaadinContext {

		private final Map<Class<?>, Object> attributes = new HashMap<>();

		@Override
		public <T> T getAttribute(Class<T> type, Supplier<T> defaultValueSupplier) {
			synchronized (attributes) {
				Object value = attributes.get(type);
				if (value == null && defaultValueSupplier != null) {
					value = defaultValueSupplier.get();
					if (value != null) {
						attributes.put(type, value);
					}
				}
				return type.cast(value);
			}
		}

		@Override
		public <T> void setAttribute(Class<T> clazz, T value) {
			synchronized (attributes) {
				if (value == null) {
					attributes.remove(clazz);
				} else {
					attributes.put(clazz, value);
				}
			}
		}

		@Override
		public void removeAttribute(Class<?> clazz) {
			synchronized (attributes) {
				attributes.remove(clazz);
			}
		}

		@Override
		public Enumeration<String> getContextParameterNames() {
			return Collections.emptyEnumeration();
		}

		@Override
		public String getContextParameter(String name) {
			return null;
		}

	}

}
