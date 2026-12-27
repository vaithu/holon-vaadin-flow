package com.iyensoft.loadtest.sample.crm.ui;

import com.iyensoft.loadtest.sample.crm.data.InventoryService;
import com.iyensoft.loadtest.sample.crm.data.Product;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;

import jakarta.annotation.security.PermitAll;

/** Stock levels of the tenant's products; a click opens the stock adjustment dialog. */
@Route("inventory")
@PageTitle("Inventory | Sample CRM")
@PermitAll
public class InventoryView extends Layout {

	private final TextField search = new TextField("Search");
	private final Grid<Product> grid = new Grid<>();

	public InventoryView(InventoryService service, AuthenticationContext auth) {
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		setSizeFull();
		search.setPlaceholder("Product or SKU");
		search.setClearButtonVisible(true);
		search.addValueChangeListener(e -> grid.getDataProvider().refreshAll());

		grid.addColumn(Product::sku).setHeader("SKU").setAutoWidth(true);
		grid.addColumn(Product::name).setHeader("Product").setAutoWidth(true);
		grid.addColumn(p -> Money.format(p.unitPriceCents())).setHeader("Unit price");
		grid.addColumn(Product::stock).setHeader("Stock");
		grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
		grid.setItems(q -> service.find(search.getValue(), q.getOffset(), q.getLimit()).stream(),
				q -> service.count(search.getValue()));
		grid.addItemClickListener(e -> new StockAdjustDialog(service, auth, e.getItem(),
				() -> grid.getDataProvider().refreshAll()).open());
		grid.setSizeFull();

		add(new H2("Inventory"), search, grid);
		setFlexGrow(grid);
	}
}
