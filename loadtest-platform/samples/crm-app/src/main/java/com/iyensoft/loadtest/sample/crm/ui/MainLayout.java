package com.iyensoft.loadtest.sample.crm.ui;

import com.iyensoft.loadtest.sample.crm.security.Tenants;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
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

		HorizontalLayout end = new HorizontalLayout(who, logout);
		end.setAlignItems(FlexComponent.Alignment.CENTER);
		HorizontalLayout bar = new HorizontalLayout(title, nav, end);
		bar.setWidthFull();
		bar.setAlignItems(FlexComponent.Alignment.CENTER);
		bar.expand(nav);
		bar.getStyle().set("padding", "0 var(--lumo-space-m)");
		addToNavbar(bar);
	}

	private static RouterLink link(String text, Class<? extends com.vaadin.flow.component.Component> view) {
		return new RouterLink(text, view);
	}
}
