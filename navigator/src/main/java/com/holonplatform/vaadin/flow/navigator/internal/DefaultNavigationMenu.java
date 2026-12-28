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
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import com.holonplatform.auth.AuthContext;
import com.holonplatform.auth.Authentication.AuthenticationListener;
import com.holonplatform.core.internal.utils.ObjectUtils;
import com.holonplatform.vaadin.flow.navigator.LocalizedPageTitleGenerator;
import com.holonplatform.vaadin.flow.navigator.NavigationMenu.SideNavBuilder;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.SvgIcon;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.MenuData;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.router.RouteData;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.router.Router;
import com.vaadin.flow.server.menu.MenuEntry;

/**
 * Default navigation menu support implementation.
 *
 * @since 12.0.1
 */
public final class DefaultNavigationMenu {

	private DefaultNavigationMenu() {
	}

	/**
	 * Get the menu entries which are accessible by the current user, using the router of given UI.
	 * @param ui The UI (not null)
	 * @return The accessible menu entries, sorted by order and title
	 */
	public static List<MenuEntry> getMenuEntries(UI ui) {
		ObjectUtils.argumentNotNull(ui, "UI must be not null");
		final Router router = ui.getInternals().getRouter();
		if (router == null) {
			return List.of();
		}
		final RouteConfiguration routeConfiguration = RouteConfiguration.forRegistry(router.getRegistry());
		return routeConfiguration.getAvailableRoutes().stream()
				.filter(route -> route.getMenuData() != null && !route.getMenuData().isExclude())
				.filter(route -> NavigationAccess.isAccessible(route.getNavigationTarget()))
				.map(route -> toMenuEntry(routeConfiguration, route)).filter(Objects::nonNull)
				.sorted(Comparator.comparing(MenuEntry::order, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(MenuEntry::title, Comparator.nullsLast(Comparator.naturalOrder())))
				.toList();
	}

	private static MenuEntry toMenuEntry(RouteConfiguration routeConfiguration, RouteData route) {
		final Class<? extends Component> target = route.getNavigationTarget();
		final String url;
		try {
			url = RouteURLResolver.resolve(routeConfiguration, target, RouteParameters.empty());
		} catch (RuntimeException e) {
			// not resolvable without parameters
			return null;
		}
		final MenuData menuData = route.getMenuData();
		final Menu menu = target.getAnnotation(Menu.class);
		final String title = (menu != null && !menu.title().isBlank())
				? LocalizedPageTitleGenerator.getLocalizedTitle(null, menu.title(), true)
				: LocalizedPageTitleGenerator.getLocalizedTitle(target, menuData.getTitle(), true);
		return new MenuEntry("/" + url, title, menuData.getOrder(), menuData.getIcon(), target);
	}

	/**
	 * Create the default menu item icon component.
	 * @param icon The icon value
	 * @return The icon component, <code>null</code> if none
	 */
	static Component createDefaultIcon(String icon) {
		if (icon == null || icon.isBlank()) {
			return null;
		}
		if (icon.indexOf(':') > 0 && icon.indexOf('/') < 0 && icon.indexOf('.') < 0) {
			return new Icon(icon);
		}
		return new SvgIcon(icon);
	}

	/**
	 * Default {@link SideNavBuilder} implementation.
	 */
	public static class DefaultSideNavBuilder implements SideNavBuilder {

		private final NavigationMenuSideNav instance = new NavigationMenuSideNav();

		@Override
		public SideNavBuilder label(String label) {
			instance.setLabel(label);
			return this;
		}

		@Override
		public SideNavBuilder iconProvider(SerializableFunction<String, Component> iconProvider) {
			ObjectUtils.argumentNotNull(iconProvider, "Icon provider must be not null");
			instance.iconProvider = iconProvider;
			return this;
		}

		@Override
		public SideNavBuilder filter(SerializablePredicate<MenuEntry> filter) {
			ObjectUtils.argumentNotNull(filter, "Filter must be not null");
			instance.filter = filter;
			return this;
		}

		@Override
		public SideNavBuilder itemConfigurator(SerializableBiConsumer<SideNavItem, MenuEntry> itemConfigurator) {
			ObjectUtils.argumentNotNull(itemConfigurator, "Item configurator must be not null");
			instance.itemConfigurator = itemConfigurator;
			return this;
		}

		@Override
		public SideNav build() {
			return instance;
		}

	}

	/**
	 * A {@link SideNav} which lists the accessible menu entries.
	 */
	static class NavigationMenuSideNav extends SideNav {

		@Serial
		private static final long serialVersionUID = 2470536346137442311L;

		SerializableFunction<String, Component> iconProvider = DefaultNavigationMenu::createDefaultIcon;
		SerializablePredicate<MenuEntry> filter;
		SerializableBiConsumer<SideNavItem, MenuEntry> itemConfigurator;

		private transient AuthContext authContext;
		private transient AuthenticationListener authenticationListener;

		@Override
		protected void onAttach(AttachEvent attachEvent) {
			super.onAttach(attachEvent);
			final UI ui = attachEvent.getUI();
			refresh(ui);
			removeAuthenticationListener();
			AuthContext.getCurrent().ifPresent(ac -> {
				final AuthenticationListener listener = authentication -> ui.access(() -> refresh(ui));
				ac.addAuthenticationListener(listener);
				this.authContext = ac;
				this.authenticationListener = listener;
			});
		}

		@Override
		protected void onDetach(DetachEvent detachEvent) {
			removeAuthenticationListener();
			super.onDetach(detachEvent);
		}

		private void removeAuthenticationListener() {
			if (authContext != null && authenticationListener != null) {
				authContext.removeAuthenticationListener(authenticationListener);
			}
			authContext = null;
			authenticationListener = null;
		}

		/**
		 * Refresh the side navigation items.
		 * @param ui The UI
		 */
		void refresh(UI ui) {
			removeAll();
			for (MenuEntry entry : getMenuEntries(ui)) {
				if (filter != null && !filter.test(entry)) {
					continue;
				}
				final SideNavItem item = new SideNavItem(entry.title(), entry.path());
				final Component icon = (iconProvider != null) ? iconProvider.apply(entry.icon()) : null;
				if (icon != null) {
					item.setPrefixComponent(icon);
				}
				if (itemConfigurator != null) {
					itemConfigurator.accept(item, entry);
				}
				addItem(item);
			}
		}

	}

}
