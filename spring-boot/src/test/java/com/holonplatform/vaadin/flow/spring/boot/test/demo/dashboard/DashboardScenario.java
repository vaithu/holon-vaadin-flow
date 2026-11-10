package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import java.util.Arrays;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Dashboard;

/**
 * The dashboard demo scenarios and their per-breakpoint column configuration.
 *
 * <p>This enum is the single source of truth for both the scenario views (which apply the columns
 * to their {@link Dashboard}) and the launcher / breakpoint badge (which display the expected
 * column count for a given screen width).
 */
public enum DashboardScenario {

	SALES("Sales overview", "dashboard-demo/sales",
			"A KPI hero strip, a 2x2 revenue chart, a Grid and charts on the default 1 / 2 / 3 / 4 column layout.",
			1, 1, 2, 3, 4, 4),

	OPERATIONS("Operations", "dashboard-demo/operations",
			"Sections with nested grids, KPI hero strips, dense packing and up to 6 columns on large screens.",
			1, 2, 2, 3, 6, 6),

	FINANCE("Finance", "dashboard-demo/finance",
			"A reading layout capped at 2 columns: a hero strip, a Grid and WIDE widgets that clamp to full width.",
			1, 1, 2, 2, 2, 2),

	EDITABLE("Editable layout", "dashboard-demo/editable",
			"Edit mode: toolbar move / resize / remove, drag and drop, events and a session-persisted layout.",
			1, 1, 2, 3, 4, 4);

	private final String title;
	private final String route;
	private final String description;
	private final int[] columns;

	DashboardScenario(String title, String route, String description, int... columns) {
		this.title = title;
		this.route = route;
		this.description = description;
		this.columns = columns;
	}

	public String getTitle() {
		return title;
	}

	public String getRoute() {
		return route;
	}

	public String getDescription() {
		return description;
	}

	/** Dashboard columns expected while the given breakpoint tier is active. */
	public int getColumns(Tier tier) {
		return columns[tier.ordinal()];
	}

	/** Dashboard columns expected for a viewport of the given CSS pixel width. */
	public int getColumnsForWidth(int width) {
		return getColumns(Tier.forWidth(width));
	}

	/** Applies this scenario's mobile-first column configuration to a dashboard. */
	public void applyColumns(Dashboard dashboard) {
		dashboard.setColumns(columns[Tier.BASE.ordinal()]);
		Arrays.stream(Tier.values())
				.filter(t -> t.getViewMode() != null)
				.forEach(t -> dashboard.setColumns(t.getViewMode(), getColumns(t)));
	}

	/** The layout.css breakpoint tiers, mobile-first. */
	public enum Tier {

		BASE("base", 0, null),
		SM("sm", 640, ViewMode.MOBILE),
		MD("md", 768, ViewMode.TABLET),
		LG("lg", 1024, ViewMode.DESKTOP),
		XL("xl", 1280, ViewMode.LARGE_DESKTOP),
		XXL("2xl", 1536, ViewMode.ULTRA_WIDE);

		private final String key;
		private final int minWidth;
		private final ViewMode viewMode;

		Tier(String key, int minWidth, ViewMode viewMode) {
			this.key = key;
			this.minWidth = minWidth;
			this.viewMode = viewMode;
		}

		public String getKey() {
			return key;
		}

		public int getMinWidth() {
			return minWidth;
		}

		public ViewMode getViewMode() {
			return viewMode;
		}

		public String getLabel() {
			return minWidth == 0 ? "< 640px" : "\u2265 " + minWidth + "px";
		}

		public static Tier forWidth(int width) {
			Tier result = BASE;
			for (Tier tier : values()) {
				if (width >= tier.minWidth) {
					result = tier;
				}
			}
			return result;
		}
	}
}
