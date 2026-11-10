package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsComponent;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.JustifyContentMode;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.router.Route;

/**
 * Finance: a reading layout capped at 2 columns from tablet upwards. Shows how to put a
 * {@link HeroStrip} (KPIs), a Chart.js chart and a Vaadin {@link Grid} on a dashboard.
 *
 * <ul>
 * <li>The key figures hero strip is {@link WidgetSize#FULL FULL}: always the whole row.</li>
 * <li>"Cash position" is {@link WidgetSize#WIDE WIDE} (3 columns) but there are never more than 2,
 * so it clamps to full width.</li>
 * <li>"P&amp;L summary" is {@link WidgetSize#TALL TALL}: on tablet and up it sits next to two
 * stacked widgets.</li>
 * <li>Custom gap and padding.</li>
 * </ul>
 */
@Route("dashboard-demo/finance")
public class FinanceDashboardView extends AbstractDashboardScenarioView {

	/** A payable shown in the AP grid. */
	record Payable(String vendor, String due, String amount) {
	}

	public FinanceDashboardView() {
		super(DashboardScenario.FINANCE, build());
	}

	static Dashboard build() {
		return Components.dashboard()
				.gap("1.5rem")
				.padding("1rem")
				.add(Components.dashboardWidget()
						.itemKey("finance.key-figures")
						.size(WidgetSize.FULL)
						.content(keyFigures())
						.build())
				.add(Components.dashboardWidget()
						.title("Cash position")
						.size(WidgetSize.WIDE)
						.headerContent(optionsButton("Cash position"))
						.content(cashChart())
						.build())
				.add(Components.dashboardWidget()
						.title("P&L summary")
						.size(WidgetSize.TALL)
						.content(new KeyValueList().asSummary()
								.addItem("Revenue", "$4.82M")
								.addItem("Cost of sales", "($2.91M)")
								.addItem("Gross margin", "$1.91M")
								.addItem("Operating expenses", "($1.12M)")
								.addItem("EBITDA", "$0.79M")
								.addItem("Depreciation", "($0.11M)")
								.addItem("Net income", "$0.52M"))
						.build())
				.add(Components.dashboardWidget()
						.title("AR aging")
						.content(ChartJs.builder()
								.type(ChartType.BAR)
								.categories("Current", "1-30", "31-60", "61-90", "90+")
								.addSeries("Receivables", 812, 344, 129, 58, 31)
								.legendEnabled(false)
								.responsive(true)
								.maintainAspectRatio(false)
								.width("100%")
								.height("10rem")
								.build())
						.build())
				.add(Components.dashboardWidget()
						.title("Budget vs actual")
						.content(meters(
								meter("Marketing", 92),
								meter("R&D", 71),
								meter("G&A", 85),
								meter("Sales", 100)))
						.build())
				.add(Components.dashboardWidget()
						.title("AP due this week")
						.size(WidgetSize.MEDIUM)
						.content(payablesGrid())
						.build())
				.add(Components.dashboardWidget()
						.title("Close notes")
						.size(WidgetSize.MEDIUM)
						.content(new Paragraph("Month-end close is on track for Nov 07. Two intercompany "
								+ "reconciliations are pending review; accrual for the Q4 bonus pool was posted on "
								+ "Nov 04."))
						.build())
				.build();
	}

	/** KPIs: one hero strip cell per key figure. */
	private static HeroStrip keyFigures() {
		return Components.heroStrip()
				.variant(HeroStrip.Variant.DARK)
				.responsive()
				.cell(c -> c.header("Revenue (MTD)").content("$4.82M").footer("\u25B2 6.1% vs Oct")
						.valueVariant(HeroStrip.ValueVariant.OK))
				.cell(c -> c.header("Gross margin").content("39.6%").footer("target 38%"))
				.cell(c -> c.header("Net income").content("$0.52M").footer("Q4 to date"))
				.cell(c -> c.header("AR > 90 days").content("$31K").footer("4 invoices")
						.valueVariant(HeroStrip.ValueVariant.ALERT))
				.build();
	}

	/** A Chart.js chart built directly with the {@link ChartJs} builder. */
	private static ChartJsComponent cashChart() {
		return ChartJs.builder()
				.type(ChartType.LINE)
				.categories("W40", "W41", "W42", "W43", "W44", "W45")
				.addSeries("Operating", 2.4, 2.1, 2.6, 2.9, 2.7, 3.1)
				.addSeries("Forecast", 2.4, 2.3, 2.5, 2.7, 2.8, 3.0)
				.legendEnabled(true)
				.responsive(true)
				.maintainAspectRatio(false)
				.width("100%")
				.height("14rem")
				.build();
	}

	/** A Vaadin Grid sized to its rows so it fits the widget. */
	private static Grid<Payable> payablesGrid() {
		Grid<Payable> grid = Components.grid(Payable.class, false);
		grid.addColumn(Payable::vendor).setHeader("Vendor").setAutoWidth(true);
		grid.addColumn(Payable::due).setHeader("Due").setAutoWidth(true);
		grid.addColumn(Payable::amount).setHeader("Amount").setAutoWidth(true);
		grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
		grid.setAllRowsVisible(true);
		grid.setItems(
				new Payable("Acme Supplies", "Nov 06", "$12,400"),
				new Payable("CloudHost", "Nov 07", "$8,950"),
				new Payable("Office Rentals", "Nov 08", "$21,000"));
		return grid;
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

	private static Button optionsButton(String title) {
		Button button = new Button(VaadinIcon.ELLIPSIS_DOTS_V.create());
		button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON, ButtonVariant.LUMO_SMALL);
		button.setAriaLabel(title + " options");
		return button;
	}
}
