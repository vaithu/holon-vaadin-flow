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

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.holonplatform.vaadin.flow.navigator.NavigationLink;
import com.holonplatform.vaadin.flow.navigator.Navigator;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.holonplatform.vaadin.flow.navigator.annotations.RouteParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;

@SuppressWarnings("serial")
public class ExampleNavigation19 {

	// tag::route1[]
	@Route("orders/:orderId/:tab?") // <1>
	public class OrderView extends Div {

		@RouteParameter // <2>
		private Long orderId;

		@RouteParameter // <3>
		private Optional<String> tab;

		@QueryParameter // <4>
		private String filter;

	}
	// end::route1[]

	// tag::route2[]
	@Route("documents/:path*") // <1>
	public class DocumentView extends Div {

		@RouteParameter
		private List<String> path; // <2>

	}

	@Route("reports/:year?")
	public class ReportView extends Div {

		@RouteParameter(defaultValue = "2025") // <3>
		private Integer year;

	}
	// end::route2[]

	public void navigator() {
		// tag::navigator1[]
		Navigator navigator = Navigator.get();

		navigator.navigation(OrderView.class).withRouteParameter("orderId", 42L) // <1>
				.withRouteParameter("tab", "lines").withQueryParameter("filter", "open").navigate();

		String url = navigator.navigation(DocumentView.class) // <2>
				.withRouteParameter("path", Arrays.asList("reports", "2025")).asLocationURL();

		navigator.navigateTo(OrderView.class, new RouteParameters("orderId", "42")); // <3>

		url = navigator.getUrl(OrderView.class, new RouteParameters("orderId", "42")); // <4>

		NavigationLink link = NavigationLink.builder(OrderView.class) // <5>
				.withRouteParameter("orderId", 42L).text("Order 42").build();
		// end::navigator1[]
	}

}
