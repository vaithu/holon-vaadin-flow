package com.holonplatform.vaadin.flow.spring.boot.test.demo.products;

import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.RowVariant;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.spring.boot.test.demo.customers.CrmLayout;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.builders.HeroStripBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;

/**
 * Product master-detail: rail with the selected product highlighted + detail pane (desktop/tablet), pushed page
 * (phone).
 */
@Route(value = "products-demo/:id", layout = CrmLayout.class)
public class ProductDetailView extends Div implements BeforeEnterObserver {

	private Product product;
	private final Div detailBody = Components.div().styleName("ep-detail").build();

	public ProductDetailView() {
		addClassName("ep-page");
		setSizeFull();
	}

	@Override
	public void beforeEnter(BeforeEnterEvent event) {
		product = event.getRouteParameters().get("id").flatMap(Products::find).orElse(null);
		if (product == null) {
			event.forwardTo(ProductListView.class);
			return;
		}
		removeAll();
		add(ResponsiveDiv.modeSwitch().desktop(this::desktop).mobile(this::mobile).fullHeight().build());
	}

	private Component desktop() {
		MasterDetailLayout<Product> masterDetail = Components.masterDetail(Product.class)
				.viewMode(ViewMode.DESKTOP)
				.master(m -> m
						.header(h -> h.heading("Products").count(String.valueOf(Products.all().size())))
						.listing(l -> l
								.items(Products::all, Products::searchText)
								.chips(Products.CHIPS)
								.columns("name")
								.search("Search SKU, name…")
								.viewModeSupplier(() -> ViewMode.MOBILE)
								.mobileViewColumn(ProductListView.mobileItem(p -> p == product ? RowVariant.SELECTED : RowVariant.NONE))
								.emptyState()
								.noResultsState())
						.selectionKey(Product::getId))
				.lazyDetail(d -> d.content(detailBody).withDetailSync(this::showDetail))
				.build();
		masterDetail.addClassName("ep-md");
		masterDetail.setDesktopMasterWidth("340px");
		masterDetail.addAttachListener(e -> masterDetail.selectItem(product));
		return masterDetail;
	}

	private void showDetail(Product p) {
		if (p == null) {
			return;
		}
		product = p;
		getUI().ifPresent(ui -> ui.getPage().getHistory().replaceState(null, "products-demo/" + p.getId()));
		detailBody.removeAll();
		detailBody.add(Components.header(p.getName())
				.breadcrumb(new BreadcrumbItem("CRM", ProductListView.class),
						new BreadcrumbItem("Products", ProductListView.class), new BreadcrumbItem(p.getSku()))
				.heading(hero(p).styleName("ep-identity").build())
				.iconAction(VaadinIcon.PRINT, "Print", null)
				.secondaryAction("Duplicate", VaadinIcon.COPY, null)
				.primaryAction("Reorder", VaadinIcon.CART, null)
				.styleName("ep-dhead")
				.build(),
				Components.div().styleName("ep-overview").add(metrics(p).styleName("ep-strip").build(), details(p)).build());
	}

	private Component mobile() {
		return Components.div().styleName("ep-mobile").styleName("ep-mdetail")
				.add(Components.header(product.getName())
						.back(ProductListView.class)
						.subtitle("CRM › Products › " + product.getSku())
						.iconAction(VaadinIcon.SHARE, "Share", null)
						.styleName("ep-mbar").styleName("ep-mbar--crumb")
						.build())
				.add(metrics(hero(product).variant(HeroStrip.Variant.DARK), product).styleName("ep-hero").build())
				.add(details(product))
				.build();
	}

	private static HeroStripBuilder hero(Product p) {
		return Components.heroStrip()
				.header(h -> h.thumbIcon(VaadinIcon.PACKAGE.create()).name(p.getName())
						.meta(p.getSku() + " · EAN " + p.getEan() + " · " + p.getSupplier()))
				.tag(p.getStatus(), "Active".equals(p.getStatus()) ? HeroStrip.TagVariant.OK : HeroStrip.TagVariant.WARN)
				.tag(p.getCategory(), HeroStrip.TagVariant.PRIM);
	}

	private static HeroStripBuilder metrics(Product p) {
		return metrics(Components.heroStrip().variant(HeroStrip.Variant.DARK), p);
	}

	private static HeroStripBuilder metrics(HeroStripBuilder hero, Product p) {
		return hero.cell(x -> x.header("Unit price").content(p.getPriceText()).footer("list"))
				.cell(x -> x.header("In stock").content(String.valueOf(p.getStock())).footer(p.getUnit())
						.valueVariant(p.getStock() < p.getReorderLevel() ? HeroStrip.ValueVariant.ALERT : HeroStrip.ValueVariant.DEFAULT))
				.cell(x -> x.header("Reorder at").content(String.valueOf(p.getReorderLevel())).footer(p.getWarehouse()))
				.cell(x -> x.header("Stock value").content(ProductListView.money(p.getStockValueAmount())).footer("at list"));
	}

	private static Component details(Product p) {
		return Components.panel()
				.header().prefix(VaadinIcon.PACKAGE.create()).heading("Product data").link("Edit", null).add()
				.content(Components.entityFormPanel(Product.class)
						.autoLabels(true)
						.properties("sku", "ean", "category", "supplier", "warehouse", "unit", "reorderLevel", "status")
						.responsiveSteps(s -> s.breakpoint("0", 1).breakpoint("520px", 2).breakpoint("780px", 3))
						.withBean(p)
						.readOnly()
						.build())
				.card().build();
	}
}
