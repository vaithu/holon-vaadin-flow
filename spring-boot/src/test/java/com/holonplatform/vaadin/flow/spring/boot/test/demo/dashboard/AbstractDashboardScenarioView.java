package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard.DashboardScenario.Tier;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.HasDynamicTitle;

/**
 * Common page chrome for a dashboard scenario: title, description, a live breakpoint badge and the
 * dashboard itself.
 *
 * <p>The badge contains one entry per {@link Tier}; {@code dashboard-demo.css} shows only the one
 * matching the current viewport, so the page itself tells you which breakpoint is active and how
 * many dashboard columns are expected. The Playwright suite asserts the badge against the
 * measured layout.
 */
@StyleSheet("context://dashboard-demo.css")
abstract class AbstractDashboardScenarioView extends Div implements HasDynamicTitle {

	private final DashboardScenario scenario;
	private final Dashboard dashboard;

	protected AbstractDashboardScenarioView(DashboardScenario scenario, Dashboard dashboard) {
		this.scenario = scenario;
		this.dashboard = dashboard;
		addClassName("demo-page");

		scenario.applyColumns(dashboard);
		dashboard.setWidthFull();

		H1 title = new H1(scenario.getTitle());
		title.addClassName("demo-page__title");
		Paragraph description = new Paragraph(scenario.getDescription());
		description.addClassName("demo-page__description");
		Anchor back = new Anchor("dashboard-demo", "All scenarios");
		back.addClassName("demo-page__back");

		Div heading = ResponsiveDiv.flex().column().gapXS().add(title, description).build();
		Div header = ResponsiveDiv.flex()
				.row().wrap().alignCenter().justifyBetween().gapM()
				.add(heading, ResponsiveDiv.flex().row().wrap().alignCenter().gapS()
						.add(breakpointBadge(scenario), back).build())
				.build();
		header.addClassName("demo-page__header");

		add(header);
		add(dashboard);
	}

	protected DashboardScenario getScenario() {
		return scenario;
	}

	protected Dashboard getDashboard() {
		return dashboard;
	}

	@Override
	public String getPageTitle() {
		return "Dashboard demo - " + scenario.getTitle();
	}

	static Div breakpointBadge(DashboardScenario scenario) {
		Div badge = new Div();
		badge.addClassName("demo-bp");
		badge.getElement().setAttribute("role", "status");
		for (Tier tier : Tier.values()) {
			int columns = scenario.getColumns(tier);
			Span entry = new Span(tier.getKey() + " \u00B7 " + tier.getLabel() + " \u00B7 " + columns
					+ (columns == 1 ? " column" : " columns"));
			entry.addClassNames("demo-bp__tier", "demo-bp__tier--" + tier.getKey());
			badge.add(entry);
		}
		return badge;
	}
}
