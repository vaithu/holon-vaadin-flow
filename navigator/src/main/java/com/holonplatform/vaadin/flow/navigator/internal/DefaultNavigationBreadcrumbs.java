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
import java.util.ArrayList;
import java.util.List;

import com.holonplatform.auth.AuthContext;
import com.holonplatform.auth.Authentication.AuthenticationListener;
import com.holonplatform.vaadin.flow.navigator.LocalizedPageTitleGenerator;
import com.holonplatform.vaadin.flow.navigator.NavigationBreadcrumbs;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.RouteReference;
import com.vaadin.flow.router.Router;
import com.vaadin.flow.router.RouterState;
import com.vaadin.flow.shared.Registration;

/**
 * Default {@link NavigationBreadcrumbs} implementation.
 *
 * @since 12.0.1
 */
public final class DefaultNavigationBreadcrumbs {

	private DefaultNavigationBreadcrumbs() {
	}

	/**
	 * Build the breadcrumbs trail for given navigation state.
	 * @param router The router
	 * @param currentTarget The current navigation target class (may be null)
	 * @param routeParameters The current route parameters
	 * @param queryParameters The current query parameters
	 * @param currentView The current view instance (may be null)
	 * @param configuration The breadcrumbs configuration
	 * @return The trail items
	 */
	static List<BreadcrumbsItem> buildTrail(Router router, Class<? extends Component> currentTarget,
			RouteParameters routeParameters, QueryParameters queryParameters, HasElement currentView,
			NavigationBreadcrumbsComponent configuration) {
		final List<BreadcrumbsItem> trail = new ArrayList<>();
		if (currentTarget == null) {
			return trail;
		}
		final List<RouteReference> hierarchy = RouteConfiguration.forRegistry(router.getRegistry())
				.getRouteHierarchy(currentTarget, routeParameters);
		if (configuration.homeTarget != null
				&& hierarchy.stream().noneMatch(r -> configuration.homeTarget.equals(r.navigationTarget()))) {
			final RouteReference home = new RouteReference(configuration.homeTarget, RouteParameters.empty());
			addItem(trail, home, configuration,
					NavigationAccess.isAccessible(configuration.homeTarget)
							? new BreadcrumbsItem(configuration.homeText, configuration.homeTarget)
							: notAccessibleItem(configuration, configuration.homeText));
		}
		for (int i = 0; i < hierarchy.size(); i++) {
			final RouteReference reference = hierarchy.get(i);
			if (i == hierarchy.size() - 1) {
				if (configuration.includeCurrent) {
					addItem(trail, reference, configuration, new BreadcrumbsItem(
							resolveCurrentTitle(router, reference, queryParameters, currentView)));
				}
			} else {
				final String title = resolveTitle(router, reference, QueryParameters.empty());
				addItem(trail, reference, configuration,
						NavigationAccess.isAccessible(reference.navigationTarget())
								? new BreadcrumbsItem(title, reference.navigationTarget(), reference.routeParameters())
								: notAccessibleItem(configuration, title));
			}
		}
		return trail;
	}

	private static BreadcrumbsItem notAccessibleItem(NavigationBreadcrumbsComponent configuration, String title) {
		return configuration.hideNotAccessible ? null : new BreadcrumbsItem(title);
	}

	private static void addItem(List<BreadcrumbsItem> trail, RouteReference reference,
			NavigationBreadcrumbsComponent configuration, BreadcrumbsItem item) {
		if (item != null) {
			if (configuration.itemConfigurator != null) {
				configuration.itemConfigurator.accept(item, reference);
			}
			trail.add(item);
		}
	}

	private static String resolveCurrentTitle(Router router, RouteReference reference,
			QueryParameters queryParameters, HasElement currentView) {
		if (currentView instanceof HasDynamicTitle dynamic && dynamic.getPageTitle() != null) {
			return dynamic.getPageTitle();
		}
		return resolveTitle(router, reference, queryParameters);
	}

	private static String resolveTitle(Router router, RouteReference reference, QueryParameters queryParameters) {
		final String title = router
				.resolvePageTitle(reference.navigationTarget(), reference.routeParameters(), queryParameters)
				.orElse("");
		return LocalizedPageTitleGenerator.getLocalizedTitle(reference.navigationTarget(), title, false);
	}

	/**
	 * Default builder.
	 */
	public static class DefaultBuilder implements NavigationBreadcrumbs.Builder {

		private final NavigationBreadcrumbsComponent instance = new NavigationBreadcrumbsComponent();

		@Override
		public NavigationBreadcrumbs.Builder home(String text, Class<? extends Component> navigationTarget) {
			if (text == null || navigationTarget == null) {
				throw new IllegalArgumentException("Home item text and navigation target must be not null");
			}
			instance.homeText = text;
			instance.homeTarget = navigationTarget;
			return this;
		}

		@Override
		public NavigationBreadcrumbs.Builder hideNotAccessible(boolean hideNotAccessible) {
			instance.hideNotAccessible = hideNotAccessible;
			return this;
		}

		@Override
		public NavigationBreadcrumbs.Builder includeCurrent(boolean includeCurrent) {
			instance.includeCurrent = includeCurrent;
			return this;
		}

		@Override
		public NavigationBreadcrumbs.Builder itemConfigurator(
				SerializableBiConsumer<BreadcrumbsItem, RouteReference> itemConfigurator) {
			instance.itemConfigurator = itemConfigurator;
			return this;
		}

		@Override
		public Breadcrumbs build() {
			return instance;
		}

	}

	/**
	 * {@link Breadcrumbs} in manual mode, rebuilt at each navigation and authentication change.
	 */
	static class NavigationBreadcrumbsComponent extends Breadcrumbs {

		@Serial
		private static final long serialVersionUID = -6214370212557102411L;

		String homeText;
		Class<? extends Component> homeTarget;
		boolean hideNotAccessible = false;
		boolean includeCurrent = true;
		SerializableBiConsumer<BreadcrumbsItem, RouteReference> itemConfigurator;

		private Registration navigationRegistration;
		private transient AuthContext authContext;
		private transient AuthenticationListener authenticationListener;

		NavigationBreadcrumbsComponent() {
			super(Mode.MANUAL);
		}

		@Override
		protected void onAttach(AttachEvent attachEvent) {
			super.onAttach(attachEvent);
			final UI ui = attachEvent.getUI();
			removeListeners();
			navigationRegistration = ui.addAfterNavigationListener(event -> {
				final List<HasElement> chain = event.getActiveChain();
				final HasElement view = chain.isEmpty() ? null : chain.get(0);
				update(ui, (view instanceof Component c) ? c.getClass() : null, event.getRouteParameters(),
						event.getLocation().getQueryParameters(), view);
			});
			refresh(ui);
			AuthContext.getCurrent().ifPresent(ac -> {
				final AuthenticationListener listener = authentication -> ui.access(() -> refresh(ui));
				ac.addAuthenticationListener(listener);
				this.authContext = ac;
				this.authenticationListener = listener;
			});
		}

		@Override
		protected void onDetach(DetachEvent detachEvent) {
			removeListeners();
			super.onDetach(detachEvent);
		}

		private void removeListeners() {
			if (navigationRegistration != null) {
				navigationRegistration.remove();
				navigationRegistration = null;
			}
			if (authContext != null && authenticationListener != null) {
				authContext.removeAuthenticationListener(authenticationListener);
			}
			authContext = null;
			authenticationListener = null;
		}

		/**
		 * Rebuild the trail using the current UI router state.
		 * @param ui The UI
		 */
		void refresh(UI ui) {
			final RouterState state = ui.routerStateSignal().peek();
			if (state != null) {
				update(ui, state.navigationTarget(), state.routeParameters(),
						state.location().getQueryParameters(), state.currentView().orElse(null));
			}
		}

		private void update(UI ui, Class<? extends Component> target, RouteParameters routeParameters,
				QueryParameters queryParameters, HasElement view) {
			final Router router = ComponentUtil.getRouter(this);
			final List<BreadcrumbsItem> trail = buildTrail(router, target,
					(routeParameters != null) ? routeParameters : RouteParameters.empty(),
					(queryParameters != null) ? queryParameters : QueryParameters.empty(), view, this);
			removeAll();
			add(trail);
		}

	}

}
