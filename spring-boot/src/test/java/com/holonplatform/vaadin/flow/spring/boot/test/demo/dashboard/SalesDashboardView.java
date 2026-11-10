package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;

/**
 * Sales overview: the default 1 / 2 / 3 / 4 column layout.
 *
 * <ul>
 * <li>The KPIs are one {@link HeroStrip} in a {@link WidgetSize#FULL FULL} widget: always the whole
 * row; its cells wrap on small screens.</li>
 * <li>Tablet: the {@link WidgetSize#LARGE LARGE} revenue chart spans the full row; "Channel mix" and
 * "Top products" pair up below it.</li>
 * <li>Laptop and up: the revenue chart takes 2 columns and 2 rows; the small widgets fill the gap.</li>
 * </ul>
 */
@Route("dashboard-demo/sales")
public class SalesDashboardView extends AbstractDashboardScenarioView {

	/** An order shown in the "Recent orders" grid. */
	record Order(String number, String customer, String date, String total, String status) {
	}

	public SalesDashboardView() {
		super(DashboardScenario.SALES, build());
	}

	static Dashboard build() {
		return Components.dashboard()
				.add(Components.dashboardWidget()
						.itemKey("sales.kpis")
						.size(WidgetSize.FULL)
						.content(kpis())
						.build())
				.add(Components.dashboardWidget()
						.title("Revenue trend")
						.size(WidgetSize.LARGE)
						.headerContent(optionsButton("Revenue trend"))
						.content(ChartJs.builder()
								.type(ChartType.LINE)
								.categories("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct",
										"Nov", "Dec")
								.addSeries("This year", 310, 295, 342, 368, 401, 389, 420, 433, 451, 468, 472, 482)
								.addSeries("Last year", 270, 262, 290, 301, 322, 330, 341, 356, 360, 377, 392, 410)
								.legendEnabled(true)
								.responsive(true)
								.maintainAspectRatio(false)
								.width("100%")
								.height("18rem")
								.build())
						.build())
				.add(Components.dashboardWidget()
						.title("Channel mix")
						.headerContent(optionsButton("Channel mix"))
						.content(ChartJs.builder()
								.type(ChartType.DOUGHNUT)
								.categories("Web", "Mobile", "Retail", "Partners")
								.addSeries("Share", 46, 31, 15, 8)
								.legendEnabled(true)
								.responsive(true)
								.maintainAspectRatio(false)
								.width("100%")
								.height("13rem")
								.build())
						.build())
				.add(Components.dashboardWidget()
						.title("Top products")
						.content(new KeyValueList().asSummary()
								.addItem("Ergo Chair Pro", "$58.2k")
								.addItem("Standing Desk 2", "$41.9k")
								.addItem("4K Monitor 27\"", "$37.4k")
								.addItem("USB-C Dock", "$22.1k")
								.addItem("Noise-cancel Headset", "$19.8k"))
						.build())
				.add(Components.dashboardWidget()
						.title("Recent orders")
						.size(WidgetSize.MEDIUM)
						.content(ordersGrid())
						.build())
				.add(Components.dashboardWidget()
						.title("Sales by region")
						.size(WidgetSize.MEDIUM)
						.headerContent(optionsButton("Sales by region"))
						.content(ChartJs.builder()
								.type(ChartType.BAR)
								.categories("North", "South", "East", "West", "Central")
								.addSeries("Q3", 120, 98, 143, 87, 64)
								.addSeries("Q4", 138, 104, 151, 99, 71)
								.legendEnabled(true)
								.responsive(true)
								.maintainAspectRatio(false)
								.width("100%")
								.height("14rem")
								.build())
						.build())
				.build();
	}

	/** KPIs: one hero strip cell per metric. */
	private static HeroStrip kpis() {
		return Components.heroStrip()
				.variant(HeroStrip.Variant.INFO)
				.responsive()
				.cell(c -> c.header("Revenue (MTD)").content("$482.3k").footer("\u25B2 12.4% vs last month")
						.valueVariant(HeroStrip.ValueVariant.OK))
				.cell(c -> c.header("New customers").content("1,284").footer("\u25B2 8.1% vs last month"))
				.cell(c -> c.header("Avg. order value").content("$96.40").footer("\u25BC 2.3% vs last month")
						.valueVariant(HeroStrip.ValueVariant.ALERT))
				.cell(c -> c.header("Conversion rate").content("3.8%").footer("\u25B2 0.4 pp vs last month"))
				.build();
	}

	private static Grid<Order> ordersGrid() {
		Grid<Order> grid = Components.grid(Order.class, false);
		grid.addColumn(Order::number).setHeader("Order").setAutoWidth(true);
		grid.addColumn(Order::customer).setHeader("Customer").setAutoWidth(true);
		grid.addColumn(Order::date).setHeader("Date").setAutoWidth(true);
		grid.addColumn(Order::total).setHeader("Total").setAutoWidth(true);
		grid.addColumn(Order::status).setHeader("Status").setAutoWidth(true);
		grid.addThemeVariants(GridVariant.LUMO_COMPACT, GridVariant.LUMO_NO_BORDER, GridVariant.LUMO_ROW_STRIPES);
		grid.setAllRowsVisible(true);
		grid.setItems(
				new Order("#10482", "Northwind Traders", "Nov 05", "$1,240.00", "Shipped"),
				new Order("#10481", "Contoso Ltd.", "Nov 05", "$318.50", "Processing"),
				new Order("#10480", "Fabrikam Inc.", "Nov 04", "$2,904.10", "Shipped"),
				new Order("#10479", "Adventure Works", "Nov 04", "$86.00", "Refunded"),
				new Order("#10478", "Tailspin Toys", "Nov 03", "$642.75", "Delivered"));
		return grid;
	}

	private static Button optionsButton(String title) {
		Button button = new Button(VaadinIcon.ELLIPSIS_DOTS_V.create());
		button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON, ButtonVariant.LUMO_SMALL);
		button.setAriaLabel(title + " options");
		return button;
	}
}
