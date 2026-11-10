package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.router.Route;
/**
 * Operations: sections with nested grids, dense packing and 1 / 2 / 2 / 3 / 6 columns.
 *
 * <ul>
 * <li>Each section opens with a {@link WidgetSize#FULL FULL} {@link HeroStrip} of KPIs.</li>
 * <li>Large phone (&ge; 640px): small widgets already pair up (the {@code MOBILE} breakpoint).</li>
 * <li>Large desktop: the {@link WidgetSize#WIDE WIDE} capacity widget takes half of the 6 columns
 * and three small widgets fill the other half.</li>
 * <li>The "Incidents" note is {@link WidgetSize#FULL FULL}: the full row on every screen.</li>
 * </ul>
 */
@Route("dashboard-demo/operations")
public class OperationsDashboardView extends AbstractDashboardScenarioView {

	/** A carrier shipment shown in the "Shipments today" grid. */
	record Shipment(String carrier, String parcels, String pallets, String cutOff, String status) {
	}

	public OperationsDashboardView() {
		super(DashboardScenario.OPERATIONS, build());
	}

	static Dashboard build() {
		DashboardWidget warehouseKpis = Components.dashboardWidget()
				.itemKey("operations.warehouse-kpis")
				.size(WidgetSize.FULL)
				.content(Components.heroStrip()
						.variant(HeroStrip.Variant.DARK)
						.responsive()
						.cell(c -> c.header("Pick rate").content("412").footer("per hour \u25B2 4.2%")
								.valueVariant(HeroStrip.ValueVariant.OK))
						.cell(c -> c.header("Pack rate").content("388").footer("per hour \u25B2 1.1%"))
						.cell(c -> c.header("Pick accuracy").content("99.2%").footer("target 99%"))
						.cell(c -> c.header("Open waves").content("12").footer("3 new"))
						.cell(c -> c.header("Backorders").content("38").footer("lines \u25B2 6")
								.valueVariant(HeroStrip.ValueVariant.ALERT))
						.cell(c -> c.header("Returns").content("21").footer("today \u25BC 9%"))
						.build())
				.build();

		DashboardWidget capacity = Components.dashboardWidget()
				.title("Zone capacity")
				.size(WidgetSize.WIDE)
				.content(meters(
						meter("Ambient A", 82),
						meter("Ambient B", 64),
						meter("Chilled", 91),
						meter("Frozen", 47),
						meter("Bulk", 58)))
				.build();

		DashboardWidget shift = Components.dashboardWidget()
				.title("Shift")
				.content(ChartJs.builder()
						.type(ChartType.DOUGHNUT)
						.categories("Pickers", "Packers", "Loaders")
						.addSeries("Count", 24, 11, 6)
						.responsive(true)
						.maintainAspectRatio(false)
						.width("100%")
						.height("10rem")
						.build())
				.build();

		DashboardWidget waves = Components.dashboardWidget()
				.title("Waves")
				.content(ChartJs.builder()
						.type(ChartType.DOUGHNUT)
						.categories("Released", "Queued")
						.addSeries("Count", 9, 3)
						.responsive(true)
						.maintainAspectRatio(false)
						.width("100%")
						.height("10rem")
						.build())
				.build();

		DashboardWidget docks = Components.dashboardWidget()
				.title("Dock doors")
				.content(ChartJs.builder()
						.type(ChartType.DOUGHNUT)
						.categories("In use", "Idle")
						.addSeries("Count", 7, 3)
						.responsive(true)
						.maintainAspectRatio(false)
						.width("100%")
						.height("10rem")
						.build())
				.build();

		DashboardWidget fulfilmentKpis = Components.dashboardWidget()
				.itemKey("operations.fulfilment-kpis")
				.size(WidgetSize.FULL)
				.content(Components.heroStrip()
						.variant(HeroStrip.Variant.INFO)
						.responsive()
						.cell(c -> c.header("Shipped today").content("2,482").footer("parcels"))
						.cell(c -> c.header("On-time rate").content("93.4%").footer("target 95%"))
						.cell(c -> c.header("SLA breaches").content("3").footer("\u25B2 2 vs yesterday")
								.valueVariant(HeroStrip.ValueVariant.ALERT))
						.build())
				.build();

		DashboardWidget shipments = Components.dashboardWidget()
				.title("Shipments today")
				.size(WidgetSize.WIDE)
				.content(shipmentsGrid())
				.build();

		DashboardWidget onTime = Components.dashboardWidget()
				.title("Carrier on-time")
				.size(WidgetSize.WIDE)
				.content(meters(
						meter("UPS", 96),
						meter("FedEx", 93),
						meter("DHL", 88),
						meter("Freight Co.", 79)))
				.build();

		DashboardWidget incidents = Components.dashboardWidget()
				.title("Incidents")
				.size(WidgetSize.FULL)
				.content(new Paragraph("Dock 4 door sensor offline since 06:12 \u00B7 Chilled zone temperature "
						+ "excursion resolved at 07:40 \u00B7 WMS wave release delayed by 9 minutes."))
				.build();

		return Components.dashboard()
				.denseLayout(true)
				.addSection("Warehouse", warehouseKpis, capacity, shift, waves, docks)
				.addSection("Fulfilment", fulfilmentKpis, shipments, onTime)
				.addSection("Alerts", incidents)
				.build();
	}

	/** Stacks labelled percentages. */
	private static VerticalLayout meters(Component... meters) {
		VerticalLayout layout = new VerticalLayout(meters);
		layout.setPadding(false);
		return layout;
	}

	/** A labelled percentage: a caption row above a full-width Vaadin {@link ProgressBar}. */
	private static VerticalLayout meter(String label, int percent) {
		ProgressBar bar = new ProgressBar(0, 100, percent);
		bar.getElement().setAttribute("aria-label", label);
		HorizontalLayout caption = new HorizontalLayout(new Span(label), new Span(percent + "%"));
		caption.setWidthFull();
		caption.setJustifyContentMode(JustifyContentMode.BETWEEN);
		VerticalLayout meter = new VerticalLayout(caption, bar);
		meter.setPadding(false);
		meter.setSpacing(false);
		return meter;
	}
	private static Grid<Shipment> shipmentsGrid() {
		Grid<Shipment> grid = Components.grid(Shipment.class, false);
		grid.addColumn(Shipment::carrier).setHeader("Carrier").setAutoWidth(true);
		grid.addColumn(Shipment::parcels).setHeader("Parcels").setAutoWidth(true);
		grid.addColumn(Shipment::pallets).setHeader("Pallets").setAutoWidth(true);
		grid.addColumn(Shipment::cutOff).setHeader("Cut-off").setAutoWidth(true);
		grid.addColumn(Shipment::status).setHeader("Status").setAutoWidth(true);
		grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
		grid.setAllRowsVisible(true);
		grid.setItems(
				new Shipment("UPS", "1,204", "18", "17:00", "Loading"),
				new Shipment("FedEx", "866", "9", "18:30", "Picking"),
				new Shipment("DHL", "412", "4", "16:00", "Departed"),
				new Shipment("Freight Co.", "0", "26", "20:00", "Scheduled"));
		return grid;
	}
}
