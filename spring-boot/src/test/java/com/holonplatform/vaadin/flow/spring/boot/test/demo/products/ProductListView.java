package com.holonplatform.vaadin.flow.spring.boot.test.demo.products;

import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.RowVariant;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.StatusVariant;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.spring.boot.test.demo.customers.CrmLayout;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Fab;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.ListingBundleBuilder;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.function.ValueProvider;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteParameters;

/**
 * Product catalogue: desktop table / phone list. Only product-specific declarations; layout, paging, chips, search
 * and styling come from the framework.
 */
@Route(value = "products-demo", layout = CrmLayout.class)
public class ProductListView extends Div {

	public ProductListView() {
		addClassName("ep-page");
		setSizeFull();
		add(ResponsiveDiv.modeSwitch().desktop(this::desktop).mobile(this::mobile).fullHeight().build());
	}

	private Component desktop() {
		ListingBundle<Product> listing = listing("Search by name, SKU, supplier…")
				.columns("name", "category", "supplier", "price", "stock", "status")
				.columnHeader("name", "Product").columnHeader("price", "Unit price")
				.columnRenderer("name", ProductListView::productCell)
				.columnRenderer("price", p -> Components.span().text(p.getPriceText()).build())
				.columnRenderer("status", p -> StatusBadge.of(p.getStatus(), p.getStatusVariant()))
				.columnGrow("name", "260px")
				.columnWidth("category", "140px").columnWidth("supplier", "160px").columnWidth("price", "120px")
				.columnWidth("stock", "96px").columnWidth("status", "140px")
				.columnAlign("price", ColumnTextAlign.END).columnAlign("stock", ColumnTextAlign.END)
				.columnPartName("price", p -> "ep-num")
				.columnPartName("stock", p -> p.getStock() < p.getReorderLevel() ? "ep-num ep-tone-warning" : "ep-num")
				.columnPartName("category", p -> "ep-mono")
				.hiddenBelow(ViewMode.LARGE_DESKTOP, "supplier")
				.rangeSummary("products")
				.paginated()
				.defaultPageSize(10)
				.build();
		listing.addClassName("ep-table");

		return Components.div().styleName("ep-list")
				.add(Components.header("Products")
						.heading("Products", HeadingLevel.H1)
						.count(Products.all().size() + " SKUs")
						.breadcrumb(new BreadcrumbItem("CRM", ProductListView.class), new BreadcrumbItem("Products"))
						.subtitle(Products.count("Active") + " active · " + Products.count("Low stock") + " low stock")
						.iconAction(VaadinIcon.DOWNLOAD, "Export", null)
						.primaryAction("New product", VaadinIcon.PLUS, () -> UI.getCurrent().navigate(NewProductView.class))
						.styleName("ep-head")
						.build())
				.add(Components.div().styleName("ep-kpis")
						.add(kpi("SKUs", String.valueOf(Products.all().size()), "in catalogue", Highlight.AccentColor.BLUE))
						.add(kpi("Stock value", money(Products.all().stream().mapToDouble(Product::getStockValueAmount).sum()),
								"at list price", Highlight.AccentColor.GREEN))
						.add(kpi("Low stock", String.valueOf(Products.count("Low stock")), "below reorder level",
								Highlight.AccentColor.ORANGE))
						.build())
				.add(Components.div().styleName("ep-viewbar").add(listing.toolbar(), listing.chips().orElseThrow()).build())
				.add(listing)
				.build();
	}

	private Component mobile() {
		ListingBundle<Product> listing = listing("Search products…")
				.columns("name")
				.viewModeSupplier(() -> ViewMode.MOBILE)
				.mobileViewColumn(mobileItem(p -> RowVariant.NONE))
				.build();
		return Components.div().styleName("ep-mobile").styleName("ep-mlist")
				.add(Components.header("Products")
						.heading("Products", HeadingLevel.H1)
						.subtitle(Products.all().size() + " SKUs · " + Products.count("Low stock") + " low stock")
						.iconAction(VaadinIcon.SEARCH, "Search", () -> listing.getSearchOptional().ifPresent(s -> s.focus()))
						.styleName("ep-mbar")
						.build())
				.add(listing.toolbar(), listing.chips().orElseThrow(), listing)
				.add(Components.fab(VaadinIcon.PLUS, Fab.Color.PRIMARY).position(Fab.Position.BOTTOM_END)
						.ariaLabel("New product").withClickListener(e -> UI.getCurrent().navigate(NewProductView.class))
						.build())
				.build();
	}

	/** The listing shared by list, phone list and master rail. */
	static ListingBundleBuilder<Product> listing(String searchPlaceholder) {
		return Components.listing(Product.class)
				.items(Products::all, Products::searchText)
				.chips(Products.CHIPS)
				.search(searchPlaceholder)
				.viewModeSupplier(() -> ViewMode.DESKTOP)
				.emptyState()
				.noResultsState()
				.onItemClick(e -> UI.getCurrent().navigate(ProductDetailView.class,
						new RouteParameters("id", e.getItem().getId())));
	}

	/** Two-line product row used on phones and in the master rail. */
	static com.vaadin.flow.data.renderer.Renderer<Product> mobileItem(ValueProvider<Product, RowVariant> variant) {
		return LitRendererBuilder.<Product>mobileListItem()
				.withRootVariant(variant)
				.withNumber(Product::getSku)
				.withWhen(p -> p.getStock() + " " + p.getUnit())
				.withVendor(Product::getName)
				.withMetaRef(p -> java.util.stream.Stream.of(p.getCategory(), p.getSupplier())
						.filter(s -> s != null && !s.isBlank()).collect(java.util.stream.Collectors.joining(" · ")))
				.withAmount(Product::getPriceText)
				.withStatus(Product::getStatus, p -> switch (p.getStatus()) {
				case "Active" -> StatusVariant.PAID;
				case "Low stock" -> StatusVariant.AWAITING;
				case "Discontinued" -> StatusVariant.OVERDUE;
				default -> StatusVariant.DUE;
				})
				.build();
	}

	static String money(double value) {
		return value >= 1_000_000 ? String.format("€%.1fM", value / 1_000_000)
				: value >= 1_000 ? String.format("€%.1fK", value / 1_000) : String.format("€%.0f", value);
	}

	private static Component productCell(Product p) {
		return Components.div().styleName("ep-id")
				.add(Components.avatar(p.getName()).build(),
						Components.div().styleName("ep-id__body")
								.add(Components.span().text(p.getName()).styleName("ep-id__name").build(),
										Components.span().text(p.getSku() + " · EAN " + p.getEan()).styleName("ep-id__meta").build())
								.build())
				.build();
	}

	private static Highlight kpi(String label, String value, String sub, Highlight.AccentColor accent) {
		return Components.highlight(label, value).subheading(sub).accentColor(accent).build();
	}
}
