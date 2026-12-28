package com.iyensoft.loadtest.sample.crm.ui;

import com.iyensoft.loadtest.sample.crm.data.CustomerService;
import com.iyensoft.loadtest.sample.crm.data.InventoryService;
import com.iyensoft.loadtest.sample.crm.data.Invoice;
import com.iyensoft.loadtest.sample.crm.data.InvoiceService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.holonplatform.vaadin.flow.internal.utility.JustifyContent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;

import jakarta.annotation.security.PermitAll;

/** The tenant's invoices, newest first, and the entry point of the multi-step invoice editor. */
@Route("invoices")
@PageTitle("Invoices | Sample CRM")
@PermitAll
public class InvoicesView extends Layout {

	public InvoicesView(InvoiceService invoices, CustomerService customers, InventoryService inventory,
			AuthenticationContext auth) {
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		setSizeFull();
		Grid<Invoice> grid = new Grid<>();
		grid.addColumn(Invoice::number).setHeader("Number").setAutoWidth(true);
		grid.addColumn(Invoice::customerName).setHeader("Customer").setAutoWidth(true);
		grid.addColumn(Invoice::lines).setHeader("Lines");
		grid.addColumn(i -> Money.format(i.totalCents())).setHeader("Total");
		grid.addColumn(Invoice::username).setHeader("Created by");
		grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
		grid.setItems(q -> invoices.recent(q.getOffset(), q.getLimit()).stream(), q -> invoices.count());
		grid.setSizeFull();

		Button create = new Button("New invoice", e -> new InvoiceEditor(invoices, customers, inventory, auth,
				() -> grid.getDataProvider().refreshAll()).open());
		create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		Layout header = LayoutBuilder.create(new H2("Invoices"), create).horizontal().spacing()
				.alignItems(AlignItems.CENTER).justifyContent(JustifyContent.BETWEEN).build();
		header.setWidthFull();

		add(header, grid);
		setFlexGrow(grid);
	}
}
