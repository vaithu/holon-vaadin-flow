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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.holonplatform.vaadin.flow.navigator.NavigationLink;
import com.holonplatform.vaadin.flow.navigator.NavigationParameterMapper;
import com.holonplatform.vaadin.flow.navigator.Navigator;
import com.holonplatform.vaadin.flow.navigator.exceptions.ForbiddenNavigationException;
import com.holonplatform.vaadin.flow.navigator.exceptions.NavigationTargetConfigurationException;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetAfterNavigationListener;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetBeforeEnterListener;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetBeforeLeaveListener;
import com.holonplatform.vaadin.flow.navigator.test.data.TestParameterType;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureAnonymousView;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureAuthView;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureDenyAllView;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureInvalidLeaveView;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureLeaveView;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureTypesView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteOrderView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteUrlParameterView;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.internal.UIInternals;
import com.vaadin.flow.component.page.History;
import com.vaadin.flow.component.page.Page;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.HighlightActions;
import com.vaadin.flow.router.HighlightConditions;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.NavigationTrigger;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.Router;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.server.VaadinContext;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.startup.ApplicationConfiguration;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;

/**
 * Navigator features tests: parameter types, security annotations, history replacement, link highlight and leave
 * guards.
 */
public class TestNavigatorFeatures {

	private VaadinContext context;
	private VaadinService service;
	private Router router;
	private UI ui;
	private UIInternals internals;
	private Navigator navigator;

	@SuppressWarnings("serial")
	@BeforeEach
	void setup() {
		context = new TestRouteParameters.MapVaadinContext();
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
		Arrays.asList(RouteOrderView.class, RouteUrlParameterView.class, FeatureTypesView.class,
				FeatureLeaveView.class).forEach(routes::setAnnotatedRoute);
		router = new Router(registry);
		when(service.getRouter()).thenReturn(router);

		ui = mock(UI.class);
		internals = mock(UIInternals.class);
		when(ui.getInternals()).thenReturn(internals);
		when(internals.getRouter()).thenReturn(router);
		navigator = Navigator.create(ui);
	}

	@AfterEach
	void cleanup() {
		CurrentInstance.clearAll();
	}

	// ------- getUrl registry

	@Test
	void testUrlParameterUsesUIRouterRegistry() {
		// no session scope is available: the UI router registry must be used
		assertEquals("rt/legacy/abc", navigator.getUrl(RouteUrlParameterView.class, "abc"));
		assertEquals("rt/legacy/abc", navigator.getUrl(RouteUrlParameterView.class, List.of("abc")));
	}

	// ------- parameter types

	@Test
	void testParameterTypesMapping() {
		final NavigationParameterMapper mapper = NavigationParameterMapper.get();

		final UUID uuid = UUID.randomUUID();
		assertEquals(List.of(uuid.toString()), mapper.serialize(uuid));
		assertEquals(List.of(uuid), mapper.deserialize(UUID.class, List.of(uuid.toString())));

		final Instant instant = Instant.parse("2025-03-04T10:15:30.123Z");
		assertEquals(List.of("2025-03-04T10:15:30.123Z"), mapper.serialize(instant));
		assertEquals(List.of(instant), mapper.deserialize(Instant.class, List.of("2025-03-04T10:15:30.123Z")));

		final ZonedDateTime zoned = ZonedDateTime.of(2025, 3, 4, 10, 15, 30, 0, ZoneId.of("Europe/Rome"));
		final List<String> serializedZoned = mapper.serialize(zoned);
		assertEquals(List.of("2025-03-04T10:15:30+01:00[Europe/Rome]"), serializedZoned);
		assertEquals(List.of(zoned), mapper.deserialize(ZonedDateTime.class, serializedZoned));

		assertEquals(List.of("7"), mapper.serialize(new TestParameterType(7)));
	}

	@Test
	void testParameterTypesConfigurationAndInjection() {
		final NavigationTargetConfiguration configuration = NavigationTargetConfiguration
				.create(FeatureTypesView.class, context);
		assertEquals(5, configuration.getQueryParameters().size());

		final UUID uuid = UUID.randomUUID();
		final String url = navigator.navigation(FeatureTypesView.class).withQueryParameter("uuid", uuid)
				.withQueryParameter("at", Instant.parse("2025-01-02T03:04:05Z"))
				.withQueryParameter("zoned", ZonedDateTime.of(2025, 1, 2, 3, 4, 5, 0, ZoneId.of("UTC")))
				.withQueryParameter("offset", OffsetDateTime.of(2025, 1, 2, 3, 4, 5, 0, ZoneOffset.ofHours(2)))
				.withQueryParameter("custom", new TestParameterType(12)).asLocationURL();

		final FeatureTypesView view = new FeatureTypesView();
		final AfterNavigationEvent event = mock(AfterNavigationEvent.class);
		when(event.getActiveChain()).thenReturn(Collections.singletonList(view));
		when(event.getLocation()).thenReturn(new Location(url));
		when(event.getRouteParameters()).thenReturn(RouteParameters.empty());
		new DefaultNavigationTargetAfterNavigationListener().afterNavigation(event);

		assertEquals(uuid, view.getUuid());
		assertEquals(Instant.parse("2025-01-02T03:04:05Z"), view.getAt());
		assertEquals(ZonedDateTime.of(2025, 1, 2, 3, 4, 5, 0, ZoneId.of("UTC")), view.getZoned());
		assertEquals(OffsetDateTime.of(2025, 1, 2, 3, 4, 5, 0, ZoneOffset.ofHours(2)), view.getOffset());
		assertEquals(new TestParameterType(12), view.getCustom());
	}

	// ------- security annotations

	@Test
	void testDenyAll() {
		final NavigationTargetConfiguration configuration = NavigationTargetConfiguration
				.create(FeatureDenyAllView.class, context);
		assertTrue(configuration.isAccessDenied());

		when(service.getInstantiator()).thenReturn(mock(Instantiator.class));
		final BeforeEnterEvent event = mock(BeforeEnterEvent.class);
		when(event.getNavigationTarget()).thenAnswer(i -> FeatureDenyAllView.class);
		when(event.getLocation()).thenReturn(new Location("ft/deny"));
		new DefaultNavigationTargetBeforeEnterListener().beforeEnter(event);
		verify(event).rerouteToError(eq(ForbiddenNavigationException.class), anyString());
	}

	@Test
	void testAnonymousAllowed() {
		final NavigationTargetConfiguration auth = NavigationTargetConfiguration.create(FeatureAuthView.class,
				context);
		assertTrue(auth.isAuthenticationRequired());
		assertFalse(auth.isAccessDenied());

		final NavigationTargetConfiguration anonymous = NavigationTargetConfiguration
				.create(FeatureAnonymousView.class, context);
		assertFalse(anonymous.isAuthenticationRequired());
		assertFalse(anonymous.getAuthentication().isPresent());
		assertTrue(anonymous.getAuthorization().isEmpty());
		assertFalse(anonymous.isAccessDenied());

		final BeforeEnterEvent event = mock(BeforeEnterEvent.class);
		when(event.getNavigationTarget()).thenAnswer(i -> FeatureAnonymousView.class);
		when(event.getLocation()).thenReturn(new Location("ft/anonymous"));
		new DefaultNavigationTargetBeforeEnterListener().beforeEnter(event);
		verify(event, never()).rerouteToError(any(Exception.class), anyString());
		verify(event, never()).rerouteToError(any(Class.class), anyString());
	}

	// ------- history replacement

	@Test
	void testReplaceHistory() {
		final Router mockRouter = mock(Router.class);
		when(internals.getRouter()).thenReturn(mockRouter);
		final Page page = mock(Page.class);
		final History history = mock(History.class);
		when(ui.getPage()).thenReturn(page);
		when(page.getHistory()).thenReturn(history);

		navigator.navigation("rt/order/1").withQueryParameter("q", "x").replaceHistory().navigate();

		final ArgumentCaptor<Location> location = ArgumentCaptor.forClass(Location.class);
		verify(mockRouter).navigate(eq(ui), location.capture(), eq(NavigationTrigger.PROGRAMMATIC));
		assertEquals("rt/order/1?q=x", location.getValue().getPathWithQueryParameters());
		verify(history).replaceState(isNull(), eq(location.getValue()));
		verify(ui, never()).navigate(anyString(), any());

		// rerouted: the active location is used
		final Location rerouted = new Location("login");
		when(internals.getActiveViewLocation()).thenReturn(rerouted);
		navigator.navigateReplacingHistory("rt/order/2", Collections.emptyMap());
		verify(history).replaceState(isNull(), eq(rerouted));
	}

	// ------- link highlight

	@Test
	void testLinkHighlight() {
		final RouterLink link = (RouterLink) NavigationLink.builder(RouteOrderView.class, router)
				.withRouteParameter("orderId", 3L).highlightCondition(HighlightConditions.sameLocation())
				.highlightAction(HighlightActions.toggleClassName("active")).build().getComponent();

		link.afterNavigation(navigationTo("rt/order/3/lines"));
		assertFalse(link.hasClassName("active"));
		link.afterNavigation(navigationTo("rt/order/3"));
		assertTrue(link.hasClassName("active"));
		link.afterNavigation(navigationTo("rt/other"));
		assertFalse(link.hasClassName("active"));

		final RouterLink prefixLink = (RouterLink) NavigationLink.builder(RouteOrderView.class, router)
				.withRouteParameter("orderId", 3L).build().getComponent();
		prefixLink.afterNavigation(navigationTo("rt/order/3/lines"));
		assertTrue(prefixLink.getElement().hasAttribute("highlight"));

		assertThrows(IllegalArgumentException.class,
				() -> NavigationLink.builder("rt/order/3").highlightCondition(null));
	}

	// ------- leave guard

	@Test
	void testOnLeave() {
		final FeatureLeaveView view = new FeatureLeaveView();
		BeforeLeaveEvent event = beforeLeave(view);
		assertEquals(2, view.getCount());
		verify(event, never()).postpone();

		final FeatureLeaveView dirty = new FeatureLeaveView();
		dirty.setDirty(true);
		event = beforeLeave(dirty);
		verify(event).postpone();
		assertTrue(dirty.getCount() >= 1);

		assertThrows(NavigationTargetConfigurationException.class,
				() -> NavigationTargetConfiguration.create(FeatureInvalidLeaveView.class, context));
	}

	private BeforeLeaveEvent beforeLeave(HasElement view) {
		final BeforeLeaveEvent event = mock(BeforeLeaveEvent.class);
		final AtomicBoolean postponed = new AtomicBoolean(false);
		when(event.getUI()).thenReturn(ui);
		when(internals.getActiveRouterTargetsChain()).thenReturn(Collections.singletonList(view));
		when(event.isPostponed()).thenAnswer(i -> postponed.get());
		doAnswer(i -> {
			postponed.set(true);
			return null;
		}).when(event).postpone();
		new DefaultNavigationTargetBeforeLeaveListener().beforeLeave(event);
		return event;
	}

	private static AfterNavigationEvent navigationTo(String location) {
		final AfterNavigationEvent event = mock(AfterNavigationEvent.class);
		when(event.getLocation()).thenReturn(new Location(location));
		return event;
	}

}
