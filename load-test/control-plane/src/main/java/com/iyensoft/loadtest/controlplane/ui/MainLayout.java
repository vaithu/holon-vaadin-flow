package com.iyensoft.loadtest.controlplane.ui;

import com.iyensoft.loadtest.controlplane.security.Roles;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.Layout;
import com.vaadin.flow.server.menu.MenuConfiguration;
import com.vaadin.flow.spring.security.AuthenticationContext;

import jakarta.annotation.security.RolesAllowed;

@Layout
@RolesAllowed(Roles.ADMIN)
public class MainLayout extends AppLayout {

	public MainLayout(AuthenticationContext auth) {
		H1 title = new H1("Load-test control plane");
		title.getStyle().set("font-size", "var(--lumo-font-size-l)").set("margin", "0");

		Span user = new Span(auth.getPrincipalName().orElse(""));
		Button logout = new Button("Sign out", e -> auth.logout());
		logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
		var header = LayoutBuilder.create(new DrawerToggle(), title, user, logout)
				.horizontal().spacing().alignItems(AlignItems.CENTER).flexGrow(title).build();
		header.setWidthFull();
		header.getStyle().set("padding-right", "var(--lumo-space-m)");
		addToNavbar(header);

		SideNav nav = new SideNav();
		MenuConfiguration.getMenuEntries().forEach(entry -> nav.addItem(new SideNavItem(entry.title(), entry.path())));
		addToDrawer(new Scroller(nav));
		setPrimarySection(Section.DRAWER);
	}
}
