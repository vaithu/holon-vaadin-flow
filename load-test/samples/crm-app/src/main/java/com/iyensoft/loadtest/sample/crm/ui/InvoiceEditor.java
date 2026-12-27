package com.iyensoft.loadtest.sample.crm.ui;

import java.util.ArrayList;
import java.util.List;

import com.iyensoft.loadtest.sample.crm.data.Customer;
import com.iyensoft.loadtest.sample.crm.data.CustomerFilter;
import com.iyensoft.loadtest.sample.crm.data.CustomerService;
import com.iyensoft.loadtest.sample.crm.data.InventoryService;
import com.iyensoft.loadtest.sample.crm.data.InvoiceService;
import com.iyensoft.loadtest.sample.crm.data.InvoiceService.InvoiceRejectedException;
import com.iyensoft.loadtest.sample.crm.data.InvoiceService.Line;
import com.iyensoft.loadtest.sample.crm.data.Product;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.security.AuthenticationContext;

/**
 * Multi-step invoice entry: choose a customer, add product lines (each a server round trip with a lazy product
 * search), then create the invoice, which decrements stock in the same transaction.
 */
class InvoiceEditor extends Dialog {

	static final int MAX_LINES = 20;
	static final String CREATED = "Invoice created";

	private final List<Line> lines = new ArrayList<>();

	InvoiceEditor(InvoiceService invoices, CustomerService customers, InventoryService inventory,
			AuthenticationContext auth, Runnable onCreated) {
		setHeaderTitle("New invoice");
		setWidth("720px");

		ComboBox<Customer> customer = new ComboBox<>("Customer");
		customer.setItems(q -> customers.find(new CustomerFilter(q.getFilter().orElse(null), "Active"),
				q.getOffset(), q.getLimit(), "name", true).stream());
		customer.setItemLabelGenerator(Customer::name);
		customer.setWidthFull();

		ComboBox<Product> product = new ComboBox<>("Product");
		product.setItems(q -> inventory.find(q.getFilter().orElse(null), q.getOffset(), q.getLimit()).stream());
		product.setItemLabelGenerator(Product::name);
		IntegerField quantity = new IntegerField("Quantity");
		quantity.setMin(1);
		quantity.setMax(1000);
		quantity.setValue(1);
		quantity.setStepButtonsVisible(true);

		Grid<Line> grid = new Grid<>();
		grid.addColumn(l -> l.product().name()).setHeader("Product").setAutoWidth(true);
		grid.addColumn(Line::quantity).setHeader("Quantity");
		grid.addColumn(l -> Money.format(l.product().unitPriceCents())).setHeader("Unit price");
		grid.addColumn(l -> Money.format((long) l.product().unitPriceCents() * l.quantity())).setHeader("Amount");
		grid.setAllRowsVisible(true);
		Span total = new Span();
		Button createButton = new Button("Create invoice");
		Runnable refresh = () -> {
			grid.setItems(lines);
			long cents = lines.stream().mapToLong(l -> (long) l.product().unitPriceCents() * l.quantity()).sum();
			total.setText("Total: " + Money.format(cents));
			createButton.setEnabled(customer.getValue() != null && !lines.isEmpty());
		};
		customer.addValueChangeListener(e -> refresh.run());

		Button add = new Button("Add line", e -> {
			Integer q = quantity.getValue();
			if (product.getValue() == null || q == null || q < 1 || q > 1000 || lines.size() >= MAX_LINES) {
				Notification.show("Choose a product and a quantity of 1 - 1000")
						.addThemeVariants(NotificationVariant.LUMO_CONTRAST);
				return;
			}
			lines.add(new Line(product.getValue(), q));
			product.clear();
			quantity.setValue(1);
			refresh.run();
		});
		var lineEntry = LayoutBuilder.create(product, quantity, add).horizontal().spacing()
				.alignItems(AlignItems.BASELINE).flexGrow(product).build();
		lineEntry.setWidthFull();

		createButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		createButton.addClickListener(e -> {
			String user = auth.getPrincipalName().orElseThrow();
			String sessionId = VaadinSession.getCurrent().getSession().getId();
			try {
				String number = invoices.create(customer.getValue(), List.copyOf(lines), user, sessionId);
				Notification.show(CREATED + ": " + number).addThemeVariants(NotificationVariant.LUMO_SUCCESS);
				close();
				onCreated.run();
			} catch (InvoiceRejectedException ex) {
				Notification.show("Invoice rejected: " + ex.getMessage())
						.addThemeVariants(NotificationVariant.LUMO_ERROR);
			}
		});
		Button cancel = new Button("Cancel", e -> close());
		refresh.run();

		add(LayoutBuilder.create(customer, lineEntry, grid, total).vertical().spacing().padding()
				.styleName(CssClasses.CLASS_UI_WIDTH_FULL).build());
		getFooter().add(cancel, createButton);
	}
}
