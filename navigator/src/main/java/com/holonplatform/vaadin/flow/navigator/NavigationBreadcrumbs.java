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

import com.holonplatform.vaadin.flow.navigator.annotations.LocalizedPageTitle;
import com.holonplatform.vaadin.flow.navigator.internal.DefaultNavigationBreadcrumbs;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.router.RouteParent;
import com.vaadin.flow.router.RouteReference;

/**
 * Navigation breadcrumbs support, which builds a Vaadin {@link Breadcrumbs} component automatically updated at each
 * navigation, using the route hierarchy (see {@link RouteParent}).
 * <p>
 * Compared to the Vaadin {@link Breadcrumbs} <code>ROUTER</code> mode:
 * <ul>
 * <li>The item titles are localized using the {@link LocalizedPageTitle} annotation, when available.</li>
 * <li>The Holon route access control is applied to the ancestor routes (see {@link Navigator#isAccessible(Class)}):
 * not accessible ancestors are rendered without a link, or hidden.</li>
 * <li>An optional <em>home</em> item can be configured as the first trail item.</li>
 * </ul>
 *
 * @since 12.0.1
 */
public interface NavigationBreadcrumbs {

	/**
	 * Get a builder to create a navigation {@link Breadcrumbs} component.
	 * @return A new {@link Builder}
	 */
	static Builder builder() {
		return new DefaultNavigationBreadcrumbs.DefaultBuilder();
	}

	/**
	 * Create a navigation {@link Breadcrumbs} component using the default configuration.
	 * @return A new navigation {@link Breadcrumbs}
	 */
	static Breadcrumbs create() {
		return builder().build();
	}

	/**
	 * Navigation breadcrumbs builder.
	 */
	interface Builder {

		/**
		 * Set a <em>home</em> item to be used as the first trail item, if not already part of the route hierarchy.
		 * @param text The home item text (not null)
		 * @param navigationTarget The home navigation target (not null)
		 * @return this
		 */
		Builder home(String text, Class<? extends Component> navigationTarget);

		/**
		 * Set whether to hide the ancestor routes which are not accessible by the current user. When
		 * <code>false</code> (the default), the not accessible ancestors are rendered as plain text items, without
		 * link.
		 * @param hideNotAccessible Whether to hide the not accessible ancestors
		 * @return this
		 */
		Builder hideNotAccessible(boolean hideNotAccessible);

		/**
		 * Set whether to include the current route as the last trail item (default <code>true</code>).
		 * @param includeCurrent Whether to include the current route
		 * @return this
		 */
		Builder includeCurrent(boolean includeCurrent);

		/**
		 * Set a callback to further configure each trail item.
		 * @param itemConfigurator The item configurator
		 * @return this
		 */
		Builder itemConfigurator(SerializableBiConsumer<BreadcrumbsItem, RouteReference> itemConfigurator);

		/**
		 * Build the {@link Breadcrumbs} component.
		 * @return The {@link Breadcrumbs} component
		 */
		Breadcrumbs build();

	}

}
