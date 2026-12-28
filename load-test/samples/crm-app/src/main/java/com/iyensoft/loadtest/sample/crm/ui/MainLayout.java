package com.iyensoft.loadtest.sample.crm.ui;

import com.iyensoft.loadtest.sample.crm.security.Tenants;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.Layout;
import com.vaadin.flow.router.RouterLink;
import com.vaadin.flow.spring.security.AuthenticationContext;

import jakarta.annotation.security.PermitAll;

/** Shared header: navigation between the workflows, the signed-in user's tenant and logout. */
@Layout
@PermitAll
public class MainLayout extends AppLayout {

	private final transient AuthenticationContext auth;

	public MainLayout(AuthenticationContext auth) {
		this.auth = auth;
		Span title = new Span("Sample CRM");
		title.getStyle().set("font-weight", "600").set("font-size", "var(--lumo-font-size-l)");

		Nav nav = new Nav(link("Customers", CustomersView.class), link("Inventory", InventoryView.class),
				link("Invoices", InvoicesView.class));
		nav.getStyle().set("display", "flex").set("gap", "var(--lumo-space-m)");

		String user = auth.getPrincipalName().orElse("?");
		Span who = new Span(user + " · " + Tenants.currentOptional().map(Tenants.Tenant::name).orElse("-"));
		who.getStyle().set("color", "var(--lumo-secondary-text-color)").set("font-size", "var(--lumo-font-size-s)");
		Button logout = new Button("Log out", e -> this.auth.logout());
		logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

		var end = LayoutBuilder.create(who, logout).horizontal().spacing().alignItems(AlignItems.CENTER).build();
		var bar = LayoutBuilder.create(title, nav, end).horizontal().spacing().alignItems(AlignItems.CENTER)
				.flexGrow(nav).build();
		bar.setWidthFull();
		bar.getStyle().set("padding", "0 var(--lumo-space-m)");
		addToNavbar(bar);
	}

	private static RouterLink link(String text, Class<? extends com.vaadin.flow.component.Component> view) {
		return new RouterLink(text, view);
	}
}
