package com.holonplatform.vaadin.flow.spring.boot.test.demo.customers;

import com.iyensoft.vaadin.flow.components.Components;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.theme.lumo.Lumo;

/**
 * Acme CRM shell (mockup {@code .appbar} + {@code .sidenav}): full-width app bar with brand mark, global
 * search, notifications and user chip; a 64px icon rail below it. Phones hide the bar - every view
 * renders its own native top bar there.
 */
@StyleSheet(Lumo.STYLESHEET)
@StyleSheet("context://breadcrumb.css")
@StyleSheet("context://entity-pages.css")
public class CrmLayout extends AppLayout {

	public CrmLayout() {
		addClassName("ep-shell");
		Div nav = Components.sideNav()
				.withItem(item("Dashboard", VaadinIcon.GRID_BIG_O))
				.withItem(new SideNavItem("Customers", CustomerListView.class, VaadinIcon.USER.create()))
				.withItem(new SideNavItem("Products", "products-demo", VaadinIcon.PACKAGE.create()))
				.withItem(item("Leads", VaadinIcon.BULLSEYE))
				.withItem(item("Quotes", VaadinIcon.FILE_TEXT_O))
				.withItem(item("Orders", VaadinIcon.CART_O))
				.withItem(item("Invoices", VaadinIcon.FILE_O))
				.withItem(item("Activity", VaadinIcon.CLOCK))
				.withItem(item("Reports", VaadinIcon.BAR_CHART_V))
				.buildWrapper();
		nav.add(Components.sideNav().withItem(item("Settings", VaadinIcon.COG_O)).buildWrapper());
		nav.addClassName("ep-rail");

		Components.appShell()
				.navbarBrandLogo(Components.span().text("A").styleName("ep-brand-mark").build())
				.navbarBrand("Acme CRM", "v3.4", CustomerListView.class)
				.search("Search customers, contacts, deals… (⌘K)")
				.notifications(1, "Helix Robotics SE · invoice 14d overdue")
				.customizeEnd(bar -> bar.addToEnd(Components.div().styleName("ep-user")
						.add(Components.avatar("Elena Lindqvist").build(),
								Components.span().text("Elena Lindqvist").styleName("ep-user__name").build(),
								Components.span().text("Sales Manager").styleName("ep-user__role").build())
						.build()))
				.drawerToggle(false)
				.nav(nav)
				.configure(this);
		setPrimarySection(Section.NAVBAR);
	}

	private static SideNavItem item(String label, VaadinIcon icon) {
		SideNavItem item = new SideNavItem(label, "", icon.create());
		item.getElement().setAttribute("title", label);
		return item;
	}
}