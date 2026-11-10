package com.holonplatform.vaadin.flow.spring.boot.test.demo.customers;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Fab;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.ListingBundleBuilder;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.Tag;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;

/**
 * Mockup {@code customer-list.html} (desktop/tablet) and {@code customer-list.mobile.html} (phone) in one
 * class: one listing definition, two compositions. Search, chips, paging, the range summary and column
 * presentation are declared on the listing builder; the look comes from {@code entity-pages.css}.
 */
@Route(value = "customers-demo", layout = CrmLayout.class)
public class CustomerListView extends Div {

	public CustomerListView() {
		addClassName("ep-page");
		setSizeFull();
		add(ResponsiveDiv.modeSwitch().desktop(this::desktop).mobile(this::mobile).fullHeight().build());
	}

	// ── desktop / tablet ────────────────────────────────────────────────────

	private Component desktop() {
		ListingBundle<Customer> listing = listing("Search by name, VAT, city, contact…")
				.columns("name", "location", "tier", "owner", "openAr", "openOrders", "arrPlain", "statusText",
						"lastActivity")
				.columnHeader("name", "Customer").columnHeader("location", "Region").columnHeader("tier", "Tier")
				.columnHeader("owner", "Owner").columnHeader("openAr", "Open AR").columnHeader("openOrders", "Open SOs")
				.columnHeader("arrPlain", "ARR").columnHeader("statusText", "Status")
				.columnHeader("lastActivity", "Last activity")
				.columnRenderer("name", c -> customerCell(c, false))
				.columnRenderer("tier", CustomerListView::tierTag)
				.columnRenderer("openAr", c -> Components.span().text(c.getOpenArPlain()).build())
				.columnRenderer("statusText", c -> StatusBadge.of(c.getStatusText(), c.getStatusVariant()))
				.columnGrow("name", "260px")
				.columnWidth("location", "140px").columnWidth("tier", "96px").columnWidth("owner", "140px")
				.columnWidth("openAr", "100px").columnWidth("openOrders", "112px").columnWidth("arrPlain", "110px")
				.columnWidth("statusText", "150px").columnWidth("lastActivity", "136px")
				.columnAlign("openAr", ColumnTextAlign.END).columnAlign("arrPlain", ColumnTextAlign.END)
				.columnAlign("openOrders", ColumnTextAlign.CENTER)
				.columnPartName("openAr", c -> switch (c.getStatus()) {
				case "Overdue" -> "ep-num ep-tone-warning";
				case "Churn-risk" -> "ep-num ep-tone-danger";
				default -> "ep-num";
				})
				.columnPartName("arrPlain", c -> "ep-num")
				.columnPartName("location", c -> "ep-mono").columnPartName("lastActivity", c -> "ep-mono")
				.hiddenBelow(ViewMode.LARGE_DESKTOP, "owner", "openOrders")
				.rangeSummary("customers")
				.paginated()
				.defaultPageSize(10)
				.build();
		listing.addClassName("ep-table");

		return Components.div().styleName("ep-list")
				.add(Components.header("Customers")
						.heading("Customers", HeadingLevel.H1)
						.count(Customers.all().size() + " total")
						.breadcrumb(new BreadcrumbItem("CRM", CustomerListView.class), new BreadcrumbItem("Customers"))
						.subtitle(Customers.count("★ T1") + " ★ T1 · " + Customers.count("★ T2") + " ★ T2 · "
								+ Customers.count("Trial") + " trial · " + Customers.count("Overdue") + " overdue")
						.iconAction(VaadinIcon.FILTER, "Filter", null)
						.iconAction(VaadinIcon.DOWNLOAD, "Export", null)
						.iconAction(VaadinIcon.BAR_CHART_V, "Insights", null)
						.primaryAction("New customer", VaadinIcon.PLUS, () -> UI.getCurrent().navigate(NewCustomerView.class))
						.styleName("ep-head")
						.build())
				.add(Components.div().styleName("ep-kpis")
						.add(Components.highlight("Total customers", String.valueOf(Customers.all().size()))
								.subheading("↑ 18 this quarter").accentColor(Highlight.AccentColor.BLUE).build())
						.add(Components.highlight("★ T1 strategic", String.valueOf(Customers.count("★ T1")))
								.subheading(share(Customers.count("★ T1")) + " of base ↑ 2")
								.accentColor(Highlight.AccentColor.PURPLE).build())
						.add(Components.highlight("Open AR balance", Customer.money(Customers.all().stream()
								.mapToDouble(Customer::getOpenAr).sum()))
								.subheading(Customers.count("Overdue") + " overdue · ↑ €22K")
								.accentColor(Highlight.AccentColor.ORANGE).build())
						.add(Components.highlight("Net new ARR (90d)", Customer.money(0.12 * Customers.all().stream()
								.mapToDouble(Customer::getArr).sum()))
								.subheading("↑ 14% vs prior 90d").accentColor(Highlight.AccentColor.GREEN).build())
						.add(Components.highlight("Churn risk", String.valueOf(Customers.count("Churn-risk")))
								.subheading("NPS < 40 · 3 follow-ups due").accentColor(Highlight.AccentColor.RED).build())
						.build())
				.add(Components.div().styleName("ep-viewbar")
						.add(listing.toolbar(), listing.chips().orElseThrow(),
								Components.button().text("Sort: Open AR").icon(VaadinIcon.SORT).tertiary().styleName("ep-sort")
										.withClickListener(e -> sortByOpenAr(listing.grid())).build())
						.build())
				.add(listing)
				.build();
	}

	// ── phone ───────────────────────────────────────────────────────────────

	private Component mobile() {
		ListingBundle<Customer> listing = listing("Search customers…")
				.columns("name", "openAr")
				.columnRenderer("name", c -> customerCell(c, true))
				.withColumn("openAr", col -> col.setVisible(false))
				.build();
		Fab fab = Components.fab(VaadinIcon.PLUS, Fab.Color.PRIMARY).position(Fab.Position.BOTTOM_END)
				.ariaLabel("New customer").withClickListener(e -> UI.getCurrent().navigate(NewCustomerView.class))
				.build();
		return Components.div().styleName("ep-mobile").styleName("ep-mlist")
				.add(Components.header("Customers")
						.heading("Customers", HeadingLevel.H1)
						.subtitle(Customers.all().size() + " · " + (Customers.count("Overdue") + Customers.count("Churn-risk"))
								+ " alerts")
						.iconAction(VaadinIcon.SORT, "Sort", () -> sortByOpenAr(listing.grid()))
						.iconAction(VaadinIcon.SEARCH, "Search", () -> listing.getSearchOptional().ifPresent(s -> s.focus()))
						.styleName("ep-mbar")
						.build())
				.add(listing.toolbar(), listing.chips().orElseThrow(), listing, fab)
				.build();
	}

	// ── shared ──────────────────────────────────────────────────────────────

	/** The listing both compositions share: in-memory source, search, quick-filter chips, row navigation. */
	private static ListingBundleBuilder<Customer> listing(String searchPlaceholder) {
		return Components.listing(Customer.class)
				.items(Customers::all, Customers::searchText)
				.chips(Customers.CHIPS)
				.search(searchPlaceholder)
				.viewModeSupplier(() -> ViewMode.DESKTOP)
				.emptyState()
				.noResultsState()
				.onItemClick(e -> UI.getCurrent().navigate(CustomerDetailView.class,
						new RouteParameters("id", e.getItem().getId())));
	}

	private static void sortByOpenAr(Grid<Customer> grid) {
		grid.sort(GridSortOrder.desc(grid.getColumnByKey("openAr")).build());
	}

	/** Avatar + name (gold ★) + mono meta line; on phones the amount and status sit on the right. */
	private static Component customerCell(Customer c, boolean phone) {
		Div name = Components.div().styleName("ep-id__name").add(Components.span().text(c.getName()).build()).build();
		if (c.isStarred()) {
			name.add(Components.span().text("★").styleName("ep-star").build());
		}
		Div cell = Components.div().styleName("ep-id")
				.add(Components.avatar(c.getName()).abbreviation(c.getInitials())
						.colorIndex(Math.abs(c.getName().hashCode()) % 7).build())
				.add(Components.div().styleName("ep-id__body")
						.add(name, Components.span().text(c.getNumber() + " · " + (phone ? c.getCity() : c.getVat()))
								.styleName("ep-id__meta").build())
						.build())
				.build();
		if (phone) {
			cell.add(Components.div().styleName("ep-id__end")
					.add(Components.span().text(Customer.money(c.getOpenAr())).styleName("ep-id__amt").build(),
							StatusBadge.of(c.getStatusText(), c.getStatusVariant()))
					.build());
		}
		return cell;
	}

	private static Tag tierTag(Customer c) {
		Tag tag = "Prospect".equals(c.getTier()) ? new Tag("Prospect") : new Tag(VaadinIcon.STAR, c.getTier());
		tag.addClassNames("ep-tag", "ep-tag--" + switch (c.getTier()) {
		case "T1" -> "gold";
		case "T2" -> "primary";
		case "Prospect" -> "violet";
		default -> "neutral";
		});
		return tag;
	}

	private static String share(long count) {
		return Math.round(100.0 * count / Math.max(1, Customers.all().size())) + "%";
	}
}
