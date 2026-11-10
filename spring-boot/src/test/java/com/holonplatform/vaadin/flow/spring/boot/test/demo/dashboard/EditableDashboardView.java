package com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.DashboardLayout;
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinSession;

/**
 * Editable layout: toolbar actions, drag and drop, events and a {@link DashboardLayout} persisted in
 * the {@link VaadinSession} so it survives page reloads (and screen-size changes). A real application
 * would store the layout per user, e.g. as JSON in a database.
 *
 * <p>Try it on a phone: the toolbar wraps under narrow widgets, move buttons still work where drag
 * and drop is awkward, and the stored layout re-flows on a larger screen.
 */
@Route("dashboard-demo/editable")
public class EditableDashboardView extends AbstractDashboardScenarioView {

	static final String SESSION_KEY = EditableDashboardView.class.getName() + ".layout";
	private static final int MAX_LOG_ENTRIES = 8;

	/** Widget catalog keyed by stable item key; each factory picks the default {@link WidgetSize}. */
	private static final Map<String, Supplier<DashboardWidget>> CATALOG = new LinkedHashMap<>();
	private static final List<String> TEAM_WIDGETS = List.of("on-call", "releases");

	static {
		CATALOG.put("kpis", () -> Components.dashboardWidget()
				.title("Key figures")
				.size(WidgetSize.FULL)
				.content(Components.heroStrip()
						.variant(HeroStrip.Variant.INFO)
						.responsive()
						.cell(c -> c.header("Revenue").content("$128.4k").footer("\u25B2 6.2% this week")
								.valueVariant(HeroStrip.ValueVariant.OK))
						.cell(c -> c.header("Orders").content("1,932").footer("\u25B2 3.4% this week"))
						.cell(c -> c.header("Visitors").content("48.1k").footer("\u25BC 1.7% this week"))
						.cell(c -> c.header("Tickets").content("57").footer("12 open")
								.valueVariant(HeroStrip.ValueVariant.ALERT))
						.build())
				.build());
		CATALOG.put("top-pages", () -> Components.dashboardWidget()
				.title("Top pages")
				.content(new KeyValueList().asSummary()
						.addItem("/pricing", "8.2k")
						.addItem("/docs", "6.9k")
						.addItem("/blog", "4.1k"))
				.build());
		CATALOG.put("devices", () -> Components.dashboardWidget()
				.title("Devices")
				.content(new KeyValueList().asSummary()
						.addItem("Desktop", "58%")
						.addItem("Mobile", "36%")
						.addItem("Tablet", "6%"))
				.build());
		CATALOG.put("traffic", () -> Components.dashboardWidget()
				.title("Traffic")
				.size(WidgetSize.LARGE)
				.headerContent(optionsButton("Traffic"))
				.content(ChartJs.builder()
						.type(ChartType.LINE)
						.categories("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
						.addSeries("Sessions", 6.1, 7.4, 7.9, 7.2, 8.8, 4.3, 3.9)
						.legendEnabled(false)
						.responsive(true)
						.maintainAspectRatio(false)
						.width("100%")
						.height("12rem")
						.build())
				.build());
		CATALOG.put("tasks", () -> Components.dashboardWidget()
				.title("Tasks")
				.size(WidgetSize.TALL)
				.content(new KeyValueList().asSummary()
						.addItem("Review Q4 forecast", "Today")
						.addItem("Approve vendor invoices", "Tomorrow")
						.addItem("Publish release notes", "Fri"))
				.build());
		CATALOG.put("on-call", () -> Components.dashboardWidget()
				.title("On call")
				.content(new KeyValueList().asSummary()
						.addItem("Primary", "A. Rivera")
						.addItem("Secondary", "J. Chen")
						.addItem("Escalation", "M. Okafor"))
				.build());
		CATALOG.put("releases", () -> Components.dashboardWidget()
				.title("Releases")
				.content(new KeyValueList().asSummary()
						.addItem("v4.2.1", "Today")
						.addItem("v4.2.0", "Mon")
						.addItem("v4.1.9", "Last week"))
				.build());
	}

	private static Button optionsButton(String title) {
		Button button = new Button(VaadinIcon.ELLIPSIS_DOTS_V.create());
		button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON, ButtonVariant.LUMO_SMALL);
		button.setAriaLabel(title + " options");
		return button;
	}

	private final Div log = new Div();

	public EditableDashboardView() {
		super(DashboardScenario.EDITABLE, new Dashboard());
		Dashboard dashboard = getDashboard();
		dashboard.setMinimumRowHeight("7rem");
		dashboard.setEditable(true);
		build(dashboard, loadLayout());

		dashboard.addItemMovedListener(e -> {
			record("Moved \u201C" + titleOf(e.getItem()) + "\u201D to position " + (e.getIndex() + 1) + " in "
					+ e.getSection().map(DashboardSection::getHeaderTitle).orElse("dashboard") + " (was "
					+ (e.getPreviousIndex() + 1) + " in "
					+ e.getPreviousSection().map(DashboardSection::getHeaderTitle).orElse("dashboard") + ")");
		});
		dashboard.addItemResizedListener(e -> record("Resized \u201C" + e.getItem().getHeaderTitle() + "\u201D to "
				+ e.getColspan() + " \u00D7 " + e.getRowspan()));
		dashboard.addItemRemovedListener(e -> record("Removed \u201C" + titleOf(e.getItem()) + "\u201D"));

		Checkbox editToggle = new Checkbox("Edit layout", true);
		editToggle.addValueChangeListener(e -> dashboard.setEditable(e.getValue()));

		Button reset = new Button("Reset layout", e -> {
			VaadinSession.getCurrent().setAttribute(SESSION_KEY, null);
			dashboard.removeAll();
			build(dashboard, null);
			appendLog("Layout reset");
		});

		Div controls = ResponsiveDiv.flex().row().wrap().alignCenter().gapM().add(editToggle, reset).build();
		controls.addClassName("demo-controls");
		addComponentAtIndex(1, controls);

		log.addClassName("demo-log");
		log.getElement().setAttribute("role", "log");
		log.getElement().setAttribute("aria-label", "Layout events");
		log.getElement().setAttribute("aria-live", "polite");
		Span empty = new Span("No changes yet. Use the item toolbars or drag widgets around.");
		empty.addClassName("demo-log__empty");
		log.add(empty);
		Div logPanel = new Div(new H2("Layout events"), log);
		logPanel.addClassName("demo-log-panel");
		add(logPanel);
	}

	private void record(String message) {
		saveLayout(getDashboard());
		appendLog(message);
	}

	private void appendLog(String message) {
		log.getChildren().filter(c -> c.hasClassName("demo-log__empty")).toList().forEach(log::remove);
		Div entry = new Div(new Span(message));
		entry.addClassName("demo-log__entry");
		log.addComponentAsFirst(entry);
		List<Component> entries = log.getChildren().toList();
		for (int i = MAX_LOG_ENTRIES; i < entries.size(); i++) {
			log.remove(entries.get(i));
		}
	}

	// ---------------------------------------------------------------------
	// Layout persistence
	// ---------------------------------------------------------------------

	/**
	 * Builds the full widget catalog in its default arrangement (every item has a stable item key)
	 * and then applies the user's saved {@link DashboardLayout}, if any.
	 */
	private static void build(Dashboard dashboard, DashboardLayout saved) {
		CATALOG.forEach((key, factory) -> {
			if (!TEAM_WIDGETS.contains(key)) {
				DashboardWidget widget = factory.get();
				widget.setItemKey(key);
				dashboard.add(widget);
			}
		});
		DashboardSection team = DashboardSection.builder().title("Team").itemKey("team").build();
		TEAM_WIDGETS.forEach(key -> {
			DashboardWidget widget = CATALOG.get(key).get();
			widget.setItemKey(key);
			team.add(widget);
		});
		dashboard.add(team);
		if (saved != null) {
			dashboard.setLayout(saved);
		}
	}

	private static DashboardLayout loadLayout() {
		return VaadinSession.getCurrent().getAttribute(SESSION_KEY) instanceof DashboardLayout layout ? layout : null;
	}

	private static void saveLayout(Dashboard dashboard) {
		VaadinSession.getCurrent().setAttribute(SESSION_KEY, dashboard.getLayout());
	}
	private static String titleOf(Component item) {
		if (item instanceof DashboardWidget widget) {
			return widget.getHeaderTitle();
		}
		return item instanceof DashboardSection section ? section.getHeaderTitle() : "item";
	}
}
