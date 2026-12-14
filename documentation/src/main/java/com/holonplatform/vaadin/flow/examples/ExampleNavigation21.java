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
package com.holonplatform.vaadin.flow.examples;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.holonplatform.vaadin.flow.navigator.HasUnsavedChanges;
import com.holonplatform.vaadin.flow.navigator.LocalizedPageTitleGenerator;
import com.holonplatform.vaadin.flow.navigator.NavigationBreadcrumbs;
import com.holonplatform.vaadin.flow.navigator.NavigationLink;
import com.holonplatform.vaadin.flow.navigator.NavigationMenu;
import com.holonplatform.vaadin.flow.navigator.Navigator;
import com.holonplatform.vaadin.flow.navigator.annotations.ConfirmLeave;
import com.holonplatform.vaadin.flow.navigator.annotations.LocalizedPageTitle;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameterRecord;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.PageTitleGenerator;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;

@SuppressWarnings("serial")
public class ExampleNavigation21 {

	public class OrdersView extends Div {
	}

	public class HomeView extends Div {
	}

	public void access() {
		// tag::access[]
		boolean canOpen = Navigator.get().isAccessible(OrdersView.class); // <1>
		boolean canOpenPath = Navigator.get().isAccessible("orders/123"); // <2>

		NavigationLink link = NavigationLink.builder(OrdersView.class).text("Orders") //
				.hideWhenNotAccessible() // <3>
				.build();
		// end::access[]
		link.getComponent().setVisible(canOpen && canOpenPath);
	}

	// tag::menu[]
	@Route("customers")
	@PageTitle("Customers")
	@Menu(order = 1, icon = "vaadin:users") // <1>
	public class CustomersView extends Div {
	}

	public SideNav createMenu() {
		return NavigationMenu.sideNav() // <2>
				.label("Main menu") //
				.filter(entry -> !entry.path().startsWith("/admin")) // <3>
				.build();
	}
	// end::menu[]

	// tag::title[]
	@Route("invoices")
	@PageTitle("Invoices")
	@LocalizedPageTitle(value = "Invoices", messageCode = "title.invoices") // <1>
	public class InvoicesView extends Div {
	}

	public PageTitleGenerator pageTitleGenerator() { // <2>
		return new LocalizedPageTitleGenerator();
	}
	// end::title[]

	// tag::confirm[]
	@Route("edit")
	public class EditView extends Div implements HasUnsavedChanges { // <1>

		private boolean modified;

		@Override
		public boolean hasUnsavedChanges() {
			return modified;
		}

	}

	@Route("customer")
	@ConfirmLeave(value = "Discard the customer changes?", messageCode = "customer.discard") // <2>
	public class CustomerView extends Div {

		@ConfirmLeave // <3>
		private final Binder<Object> binder = new Binder<>();

	}
	// end::confirm[]

	// tag::signal[]
	@Route("products")
	public class ProductsView extends Div {

		@QueryParameter(defaultValue = "1")
		private final ValueSignal<Integer> page = new ValueSignal<>(1); // <1>

		@QueryParameter("q")
		private final ValueSignal<String> search = new ValueSignal<>(null);

		public ProductsView() {
			Signal.effect(this, () -> reload(search.get(), page.get())); // <2>
		}

		public void nextPage() {
			page.set(page.peek() + 1); // <3>
		}

		private void reload(String search, Integer page) {
			// load the data
		}

	}
	// end::signal[]

	// tag::record[]
	public record OrderFilter(String customer, // <1>
			@QueryParameter(value = "p", defaultValue = "1") int page, // <2>
			List<String> tags, Optional<LocalDate> from) {
	}

	@Route("orders")
	public class OrderListView extends Div {

		@QueryParameterRecord // <3>
		private OrderFilter filter;

		@QueryParameterRecord(prefix = "other.") // <4>
		private OrderFilter other;

	}

	public void navigateWithRecord() {
		Navigator.get().navigation("orders")
				.withQueryParameters(new OrderFilter("acme", 2, List.of("new"), Optional.empty())) // <5>
				.navigate();
	}
	// end::record[]

	public void breadcrumbs() {
		// tag::breadcrumbs[]
		Breadcrumbs breadcrumbs = NavigationBreadcrumbs.builder() //
				.home("Home", HomeView.class) // <1>
				.hideNotAccessible(true) // <2>
				.includeCurrent(true) // <3>
				.itemConfigurator((item, route) -> item.addClassName("crumb")) // <4>
				.build();
		// end::breadcrumbs[]
		breadcrumbs.getElement();
	}

}
