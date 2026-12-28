package com.iyensoft.loadtest.sample.crm.ui;

import java.util.List;

import com.iyensoft.loadtest.sample.crm.data.Customer;
import com.iyensoft.loadtest.sample.crm.data.CustomerFilter;
import com.iyensoft.loadtest.sample.crm.data.CustomerService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.QuerySortOrder;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;

import jakarta.annotation.security.PermitAll;

@Route("")
@PageTitle("Customers | Sample CRM")
@PermitAll
public class CustomersView extends Layout {

	static final String ALL = "All";

	private final CustomerService service;
	private final TextField search = new TextField("Search");
	private final Select<String> status = new Select<>();
	private final Grid<Customer> grid = new Grid<>();

	public CustomersView(CustomerService service, AuthenticationContext auth) {
		this.service = service;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		setSizeFull();


		search.setPlaceholder("Name or email");
		search.setClearButtonVisible(true);
		search.addValueChangeListener(e -> grid.getDataProvider().refreshAll());

		status.setLabel("Status");
		status.setItems(List.of(ALL, "Active", "Prospect", "Inactive"));
		status.setValue(ALL);
		status.addValueChangeListener(e -> grid.getDataProvider().refreshAll());

		grid.addColumn(Customer::name).setHeader("Name").setSortProperty("name").setAutoWidth(true);
		grid.addColumn(Customer::email).setHeader("Email").setSortProperty("email").setAutoWidth(true);
		grid.addColumn(Customer::city).setHeader("City").setSortProperty("city");
		grid.addColumn(Customer::status).setHeader("Status").setSortProperty("status");
		grid.addColumn(Customer::creditLimit).setHeader("Credit limit").setSortProperty("creditLimit");
		grid.addThemeVariants(GridVariant.LUMO_ROW_STRIPES);
		grid.setItems(query -> {
			List<QuerySortOrder> sort = query.getSortOrders();
			String property = sort.isEmpty() ? "name" : sort.get(0).getSorted();
			boolean asc = sort.isEmpty() || sort.get(0).getDirection() == SortDirection.ASCENDING;
			return service.find(filter(), query.getOffset(), query.getLimit(), property, asc).stream();
		}, query -> service.count(filter()));
		grid.addItemClickListener(e -> new CustomerEditor(service, auth, e.getItem(),
				() -> grid.getDataProvider().refreshAll()).open());
		grid.setSizeFull();

		Layout toolbar = LayoutBuilder.create(search, status).horizontal().spacing()
				.alignItems(AlignItems.BASELINE).build();
		add(new H2("Customers"), toolbar, grid);
		setFlexGrow(grid);
	}

	private CustomerFilter filter() {
		String selected = status.getValue();
		return new CustomerFilter(search.getValue(), selected == null || ALL.equals(selected) ? null : selected);
	}
}
