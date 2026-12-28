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
package com.holonplatform.vaadin.flow.navigator;

import java.util.List;

import com.holonplatform.vaadin.flow.navigator.annotations.LocalizedPageTitle;
import com.holonplatform.vaadin.flow.navigator.internal.DefaultNavigationMenu;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.server.menu.MenuEntry;

/**
 * Navigation menu support, which provides the menu entries declared using the Vaadin {@link Menu} annotation on route
 * target classes, filtered according to the Holon route access control (see {@link Navigator#isAccessible(Class)}).
 * <p>
 * The menu entry titles are localized using the Holon localization support: the {@link Menu} title, if specified, is
 * used as message code, otherwise the {@link LocalizedPageTitle} annotation, if available, or the page title is used.
 * </p>
 * <p>
 * Unlike the Vaadin <code>MenuConfiguration</code>, which only takes into account the Vaadin access control, the
 * Holon <code>@Authenticate</code>, <code>@RolesAllowed</code>, <code>@PermitAll</code>, <code>@DenyAll</code> and
 * <code>@AnonymousAllowed</code> route annotations are used to filter the menu entries.
 * </p>
 *
 * @since 12.0.1
 */
public interface NavigationMenu {

	/**
	 * Get the menu entries which are accessible by the current user, using the current UI router.
	 * @return The accessible menu entries, sorted by order and title (empty if no current UI is available)
	 */
	static List<MenuEntry> getMenuEntries() {
		final UI ui = UI.getCurrent();
		return (ui != null) ? getMenuEntries(ui) : List.of();
	}

	/**
	 * Get the menu entries which are accessible by the current user, using the router of given UI.
	 * @param ui The UI (not null)
	 * @return The accessible menu entries, sorted by order and title
	 */
	static List<MenuEntry> getMenuEntries(UI ui) {
		return DefaultNavigationMenu.getMenuEntries(ui);
	}

	/**
	 * Get a builder to create a {@link SideNav} component which lists the accessible menu entries.
	 * <p>
	 * The side navigation items are refreshed each time the component is attached to the UI and each time the
	 * current <code>AuthContext</code> authentication changes while the component is attached.
	 * </p>
	 * @return A new {@link SideNavBuilder}
	 */
	static SideNavBuilder sideNav() {
		return new DefaultNavigationMenu.DefaultSideNavBuilder();
	}

	/**
	 * Builder to create a navigation menu {@link SideNav}.
	 */
	interface SideNavBuilder {

		/**
		 * Set the side navigation label.
		 * @param label The label to set
		 * @return this
		 */
		SideNavBuilder label(String label);

		/**
		 * Set the function to use to create the menu item prefix component from the {@link Menu} icon value.
		 * <p>
		 * By default, an icon value in the <code>collection:name</code> format (for example
		 * <code>custom:home</code>) is rendered using a Vaadin <code>Icon</code>, otherwise using a Vaadin
		 * <code>SvgIcon</code> using the icon value as source.
		 * </p>
		 * @param iconProvider The icon provider, which may return <code>null</code> for no icon (not null)
		 * @return this
		 */
		SideNavBuilder iconProvider(SerializableFunction<String, Component> iconProvider);

		/**
		 * Set an additional menu entry filter.
		 * @param filter The filter (not null)
		 * @return this
		 */
		SideNavBuilder filter(SerializablePredicate<MenuEntry> filter);

		/**
		 * Set a configurator to customize each side navigation item.
		 * @param itemConfigurator The item configurator (not null)
		 * @return this
		 */
		SideNavBuilder itemConfigurator(SerializableBiConsumer<SideNavItem, MenuEntry> itemConfigurator);

		/**
		 * Build the {@link SideNav}.
		 * @return A new {@link SideNav} instance
		 */
		SideNav build();

	}

}
