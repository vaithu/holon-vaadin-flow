package com.holonplatform.vaadin.flow.navigator.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.navigator.HasUnsavedChanges;
import com.holonplatform.vaadin.flow.navigator.LocalizedPageTitleGenerator;
import com.holonplatform.vaadin.flow.navigator.NavigationMenu;
import com.holonplatform.vaadin.flow.navigator.Navigator;
import com.holonplatform.vaadin.flow.navigator.annotations.ConfirmLeave;
import com.holonplatform.vaadin.flow.navigator.annotations.LocalizedPageTitle;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameterRecord;
import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.holonplatform.vaadin.flow.navigator.exceptions.InvalidNavigationParameterException;
import com.holonplatform.vaadin.flow.navigator.exceptions.NavigationTargetConfigurationException;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration;
import com.holonplatform.vaadin.flow.navigator.internal.config.NavigationTargetConfiguration.ParameterContainerType;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetAfterNavigationListener;
import com.holonplatform.vaadin.flow.navigator.internal.listeners.DefaultNavigationTargetBeforeLeaveListener;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureAuthView;
import com.holonplatform.vaadin.flow.navigator.test.routes.FeatureDenyAllView;
import com.holonplatform.vaadin.flow.navigator.test.routes.RouteOrderView;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.internal.UIInternals;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.di.Instantiator;
import com.vaadin.flow.function.DeploymentConfiguration;
import com.vaadin.flow.internal.CurrentInstance;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveEvent.ContinueNavigationAction;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.Router;
import com.vaadin.flow.server.VaadinContext;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.menu.MenuEntry;
import com.vaadin.flow.server.startup.ApplicationConfiguration;
import com.vaadin.flow.server.startup.ApplicationRouteRegistry;
import com.vaadin.flow.signals.local.ValueSignal;

import jakarta.annotation.security.DenyAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Navigator extension features tests: access check, menu, localized titles, unsaved changes guard, signal
 * parameters, parameters validation and record parameters.
 */
@SuppressWarnings("serial")
public class TestNavigatorExtensions {

	private VaadinContext context;
	private VaadinService service;
	private Router router;
	private UI ui;
	private UIInternals internals;
	private Navigator navigator;

	@BeforeEach
	void setup() {
		context = new TestRouteParameters.MapVaadinContext();
		service = mock(VaadinService.class);
		when(service.getContext()).thenReturn(context);
		final DeploymentConfiguration deploymentConfiguration = mock(DeploymentConfiguration.class);
		when(deploymentConfiguration.isProductionMode()).thenReturn(true);
		when(service.getDeploymentConfiguration()).thenReturn(deploymentConfiguration);
		when(service.getInstantiator()).thenReturn(mock(Instantiator.class));
		final ApplicationConfiguration applicationConfiguration = mock(ApplicationConfiguration.class);
		when(applicationConfiguration.isProductionMode()).thenReturn(true);
		context.setAttribute(ApplicationConfiguration.class, applicationConfiguration);
		CurrentInstance.set(VaadinService.class, service);

		final ApplicationRouteRegistry registry = new ApplicationRouteRegistry(context) {
		};
		final RouteConfiguration routes = RouteConfiguration.forRegistry(registry);
		Arrays.asList(RouteOrderView.class, FeatureDenyAllView.class, FeatureAuthView.class, MenuFirstView.class,
				MenuSecondView.class, MenuDeniedView.class).forEach(routes::setAnnotatedRoute);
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

	// ------- access check

	@Test
	void testAccessCheck() {
		assertTrue(navigator.isAccessible(RouteOrderView.class));
		assertFalse(navigator.isAccessible(FeatureDenyAllView.class));
		// authentication required, no AuthContext available
		assertFalse(navigator.isAccessible(FeatureAuthView.class));

		assertTrue(navigator.isAccessible("rt/order/3"));
		assertTrue(navigator.isAccessible("/rt/order/3?q=1"));
		assertFalse(navigator.isAccessible("ft/deny"));
		// unknown route
		assertFalse(navigator.isAccessible("not/existing"));
	}

	// ------- menu

	@Test
	void testMenuEntries() {
		final List<MenuEntry> entries = NavigationMenu.getMenuEntries(ui);
		assertEquals(2, entries.size());
		assertEquals("/menu/first", entries.get(0).path());
		assertEquals("First", entries.get(0).title());
		assertEquals("/menu/second", entries.get(1).path());
		assertEquals("Second title", entries.get(1).title());
	}

	// ------- localized title

	@Test
	void testLocalizedPageTitle() {
		assertEquals("Second title", LocalizedPageTitleGenerator.getLocalizedTitle(MenuSecondView.class, "x", false));
		assertEquals("Plain", LocalizedPageTitleGenerator.getLocalizedTitle(MenuFirstView.class, "Plain", false));
		assertEquals("Plain", LocalizedPageTitleGenerator.getLocalizedTitle(MenuFirstView.class, "Plain", true));
	}

	// ------- unsaved changes guard

	@Test
	void testConfirmLeaveConfiguration() {
		assertFalse(NavigationTargetConfiguration.create(RouteOrderView.class, context).getConfirmLeaveMessage()
				.isPresent());

		final NavigationTargetConfiguration dirty = NavigationTargetConfiguration.create(DirtyView.class, context);
		assertEquals(ConfirmLeave.DEFAULT_MESSAGE, dirty.getConfirmLeaveMessage().get().getMessage());
		assertTrue(dirty.getConfirmLeaveFields().isEmpty());

		final NavigationTargetConfiguration fields = NavigationTargetConfiguration.create(DirtyFieldsView.class,
				context);
		assertEquals("Custom", fields.getConfirmLeaveMessage().get().getMessage());
		assertEquals("custom.code", fields.getConfirmLeaveMessage().get().getMessageCode());
		assertEquals(2, fields.getConfirmLeaveFields().size());

		assertThrows(NavigationTargetConfigurationException.class,
				() -> NavigationTargetConfiguration.create(InvalidDirtyView.class, context));
	}

	@Test
	void testConfirmLeave() {
		final DirtyView clean = new DirtyView();
		assertNull(beforeLeave(clean).message.get());

		final DirtyView dirty = new DirtyView();
		dirty.dirty = true;
		final LeaveResult result = beforeLeave(dirty);
		verify(result.event).postpone();
		assertEquals(ConfirmLeave.DEFAULT_MESSAGE, result.message.get().getMessage());

		final DirtyFieldsView fields = new DirtyFieldsView();
		LeaveResult fieldsResult = beforeLeave(fields);
		verify(fieldsResult.event, never()).postpone();

		fields.changes.set(true);
		fieldsResult = beforeLeave(fields);
		verify(fieldsResult.event).postpone();
		assertEquals("Custom", fieldsResult.message.get().getMessage());
	}

	private LeaveResult beforeLeave(HasElement view) {
		final BeforeLeaveEvent event = mock(BeforeLeaveEvent.class);
		final AtomicBoolean postponed = new AtomicBoolean(false);
		when(event.getUI()).thenReturn(ui);
		when(internals.getActiveRouterTargetsChain()).thenReturn(Collections.singletonList(view));
		when(event.isPostponed()).thenAnswer(i -> postponed.get());
		final ContinueNavigationAction action = mock(ContinueNavigationAction.class);
		doAnswer(i -> {
			postponed.set(true);
			return action;
		}).when(event).postpone();
		final AtomicReference<Localizable> message = new AtomicReference<>();
		new DefaultNavigationTargetBeforeLeaveListener() {
			@Override
			protected void confirmLeave(ContinueNavigationAction a, Localizable m) {
				message.set(m);
			}
		}.beforeLeave(event);
		return new LeaveResult(event, message);
	}

	private record LeaveResult(BeforeLeaveEvent event, AtomicReference<Localizable> message) {
	}

	// ------- signal parameters

	@Test
	void testSignalParameters() {
		final NavigationTargetConfiguration configuration = NavigationTargetConfiguration.create(SignalView.class,
				context);
		assertEquals(ParameterContainerType.SIGNAL, configuration.getQueryParameters().get("q").getParameterContainerType());
		assertEquals(Integer.class, configuration.getQueryParameters().get("page").getType());

		final SignalView view = new SignalView();
		final ValueSignal<String> q = view.q;
		afterNavigation(view, "sig?q=abc&page=3");
		assertTrue(q == view.q);
		assertEquals("abc", view.q.peek());
		assertNotNull(view.page);
		assertEquals(3, view.page.peek());

		afterNavigation(view, "sig");
		assertNull(view.q.peek());
		assertEquals(1, view.page.peek());

		assertThrows(NavigationTargetConfigurationException.class,
				() -> NavigationTargetConfiguration.create(InvalidSignalRouteView.class, context));
	}

	// ------- parameters validation

	@Test
	void testParameterValidation() {
		final NavigationTargetConfiguration configuration = NavigationTargetConfiguration
				.create(ValidatedView.class, context);
		assertEquals(3, configuration.getValidatedParameterFields().size());

		final ValidatedView view = new ValidatedView();
		afterNavigation(view, "val?q=abc&page=2&filter.customer=xy");
		assertEquals(2, view.page);

		final InvalidNavigationParameterException e = assertThrows(InvalidNavigationParameterException.class,
				() -> afterNavigation(new ValidatedView(), "val?q=%20&page=0&filter.customer=x"));
		assertTrue(e.getMessage().contains("page"), e.getMessage());
		assertTrue(e.getMessage().contains("q"), e.getMessage());
		assertTrue(e.getMessage().contains("filter.customer"), e.getMessage());
	}

	// ------- record parameters

	@Test
	void testRecordParameters() {
		final NavigationTargetConfiguration configuration = NavigationTargetConfiguration.create(RecordView.class,
				context);
		assertEquals(2, configuration.getRecordQueryParameters().size());
		assertEquals(4, configuration.getRecordQueryParameters().get(0).getComponents().size());

		final Filter filter = new Filter("acme", 3, List.of("a", "b"), Optional.of(LocalDate.of(2025, 1, 2)));
		final String url = navigator.navigation("rec").withQueryParameters(filter)
				.withQueryParameters("o.", new Filter(null, 5, List.of(), Optional.empty())).asLocationURL();
		assertTrue(url.contains("p=3"), url);
		assertTrue(url.contains("o.p=5"), url);
		assertFalse(url.contains("o.customer"), url);

		final RecordView view = new RecordView();
		afterNavigation(view, url);
		assertEquals(filter, view.filter);
		assertEquals(new Filter(null, 5, List.of(), Optional.empty()), view.other);

		afterNavigation(view, "rec");
		assertEquals(new Filter(null, 1, List.of(), Optional.empty()), view.filter);

		assertThrows(NavigationTargetConfigurationException.class,
				() -> NavigationTargetConfiguration.create(InvalidRecordView.class, context));
		assertThrows(NavigationTargetConfigurationException.class,
				() -> NavigationTargetConfiguration.create(DuplicateRecordView.class, context));
	}

	private static void afterNavigation(HasElement view, String location) {
		final AfterNavigationEvent event = mock(AfterNavigationEvent.class);
		when(event.getActiveChain()).thenReturn(Collections.singletonList(view));
		when(event.getLocation()).thenReturn(new Location(location));
		when(event.getRouteParameters()).thenReturn(RouteParameters.empty());
		new DefaultNavigationTargetAfterNavigationListener().afterNavigation(event);
	}

	// ------- test views

	@Route("menu/first")
	@PageTitle("First")
	@Menu(order = 1)
	public static class MenuFirstView extends Div {
	}

	@Route("menu/second")
	@PageTitle("Second")
	@LocalizedPageTitle(value = "Second title", messageCode = "second.title")
	@Menu(order = 2)
	public static class MenuSecondView extends Div {
	}

	@Route("menu/denied")
	@DenyAll
	@Menu(order = 0)
	public static class MenuDeniedView extends Div {
	}

	@Route("dirty")
	public static class DirtyView extends Div implements HasUnsavedChanges {
		boolean dirty;

		@Override
		public boolean hasUnsavedChanges() {
			return dirty;
		}
	}

	@Route("dirty-fields")
	@ConfirmLeave(value = "Custom", messageCode = "custom.code")
	public static class DirtyFieldsView extends Div {
		final AtomicBoolean changes = new AtomicBoolean(false);

		@ConfirmLeave
		private final HasUnsavedChanges source = changes::get;

		@ConfirmLeave
		private final Binder<Object> binder = new Binder<>();
	}

	@Route("dirty-invalid")
	public static class InvalidDirtyView extends Div {
		@ConfirmLeave
		private String value;
	}

	@Route("sig")
	public static class SignalView extends Div {
		@QueryParameter
		final ValueSignal<String> q = new ValueSignal<>("initial");

		@QueryParameter(defaultValue = "1")
		ValueSignal<Integer> page;
	}

	@Route("sig/:id")
	public static class InvalidSignalRouteView extends Div {
		@RouteParameter
		ValueSignal<String> id;
	}

	public record Customer(@Size(min = 2) String customer) {
	}

	@Route("val")
	public static class ValidatedView extends Div {
		@QueryParameter
		@NotBlank
		String q;

		@QueryParameter
		@Min(1)
		int page;

		@QueryParameterRecord(prefix = "filter.")
		@Valid
		Customer filter;

		@QueryParameter
		String notValidated;
	}

	public record Filter(String customer, @QueryParameter(value = "p", defaultValue = "1") int page,
			List<String> tags, Optional<LocalDate> from) {
	}

	@Route("rec")
	public static class RecordView extends Div {
		@QueryParameterRecord
		Filter filter;

		@QueryParameterRecord(prefix = "o.")
		Filter other;
	}

	@Route("rec-invalid")
	public static class InvalidRecordView extends Div {
		@QueryParameterRecord
		Set<String> filter;
	}

	@Route("rec-duplicate")
	public static class DuplicateRecordView extends Div {
		@QueryParameter
		String customer;

		@QueryParameterRecord
		Filter filter;
	}

}
