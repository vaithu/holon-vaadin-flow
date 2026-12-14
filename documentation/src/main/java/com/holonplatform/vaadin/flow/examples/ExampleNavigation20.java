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

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.UUID;

import com.holonplatform.auth.annotations.Authenticate;
import com.holonplatform.vaadin.flow.navigator.NavigationLink;
import com.holonplatform.vaadin.flow.navigator.Navigator;
import com.holonplatform.vaadin.flow.navigator.annotations.OnLeave;
import com.holonplatform.vaadin.flow.navigator.annotations.QueryParameter;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeLeaveEvent;
import com.vaadin.flow.router.BeforeLeaveEvent.ContinueNavigationAction;
import com.vaadin.flow.router.HighlightActions;
import com.vaadin.flow.router.HighlightConditions;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import jakarta.annotation.security.DenyAll;

@SuppressWarnings("serial")
public class ExampleNavigation20 {

	// tag::onleave[]
	@Route("some/path")
	public class EditView extends Div {

		private boolean dirty;

		@OnLeave // <1>
		public void onLeave() {
			// release resources
		}

		@OnLeave // <2>
		public void confirmLeave(BeforeLeaveEvent event) {
			if (dirty) {
				final ContinueNavigationAction action = event.postpone(); // <3>
				askUserConfirmation(() -> action.proceed()); // <4>
			}
		}

		private void askUserConfirmation(Runnable onConfirm) {
			// open a confirmation dialog and invoke onConfirm if the user confirms
		}

	}
	// end::onleave[]

	// tag::types[]
	@Route("some/path")
	public class TypesView extends Div {

		@QueryParameter
		private UUID id; // <1>

		@QueryParameter
		private Instant since; // <2>

		@QueryParameter
		private ZonedDateTime at; // <3>

	}
	// end::types[]

	public void replaceHistory() {
		// tag::replace[]
		Navigator.get().navigation("orders").withQueryParameter("status", "open").replaceHistory() // <1>
				.navigate();

		Navigator.get().navigateReplacingHistory("orders", Collections.singletonMap("status", "closed")); // <2>
		// end::replace[]
	}

	public void highlight() {
		// tag::highlight[]
		NavigationLink link = NavigationLink.builder("orders") //
				.highlightCondition(HighlightConditions.sameLocation()) // <1>
				.highlightAction(HighlightActions.toggleClassName("active")) // <2>
				.text("Orders").build();
		// end::highlight[]
		link.getComponent();
	}

	// tag::security[]
	@Authenticate
	public class MainLayout extends Div implements RouterLayout {

	}

	@AnonymousAllowed // <1>
	@Route(value = "public", layout = MainLayout.class)
	public class PublicView extends Div {

	}

	@DenyAll // <2>
	@Route(value = "disabled", layout = MainLayout.class)
	public class DisabledView extends Div {

	}
	// end::security[]

}
