package com.iyensoft.loadtest.sample.crm.ui;

import java.util.List;

import com.iyensoft.loadtest.sample.crm.data.Customer;
import com.iyensoft.loadtest.sample.crm.data.CustomerService;
import com.iyensoft.loadtest.sample.crm.data.CustomerService.SaveOutcome;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.security.AuthenticationContext;

class CustomerEditor extends Dialog {

	/** Mutable form bean; {@link Customer} itself is an immutable record. */
	static final class Form {
		String name;
		String email;
		String status;
		Integer creditLimit;
	}

	CustomerEditor(CustomerService service, AuthenticationContext auth, Customer customer, Runnable onSaved) {
		setHeaderTitle("Edit " + customer.name());

		TextField name = new TextField("Name");
		EmailField email = new EmailField("Email");
		Select<String> status = new Select<>();
		status.setLabel("Customer status");
		status.setItems(List.of("Active", "Prospect", "Inactive"));
		IntegerField credit = new IntegerField("Credit limit");
		credit.setMin(0);
		credit.setMax(1_000_000);

		Binder<Form> binder = new Binder<>();
		binder.forField(name).asRequired().bind(f -> f.name, (f, v) -> f.name = v);
		binder.forField(email).asRequired().bind(f -> f.email, (f, v) -> f.email = v);
		binder.forField(status).asRequired().bind(f -> f.status, (f, v) -> f.status = v);
		binder.forField(credit).asRequired()
				.withValidator(v -> v >= 0 && v <= 1_000_000, "Credit limit must be 0 - 1,000,000")
				.bind(f -> f.creditLimit, (f, v) -> f.creditLimit = v);

		Form form = new Form();
		form.name = customer.name();
		form.email = customer.email();
		form.status = customer.status();
		form.creditLimit = customer.creditLimit();
		binder.readBean(form);

		Button save = new Button("Save", e -> {
			if (!binder.writeBeanIfValid(form)) {
				return;
			}
			String user = auth.getPrincipalName().orElseThrow();
			String sessionId = VaadinSession.getCurrent().getSession().getId();
			SaveOutcome outcome = service.save(customer, form.name, form.email, form.status, form.creditLimit,
					user, sessionId);
			if (outcome == SaveOutcome.SAVED) {
				Notification.show("Customer saved").addThemeVariants(NotificationVariant.LUMO_SUCCESS);
				close();
				onSaved.run();
			} else {
				Notification.show("Customer was changed by someone else")
						.addThemeVariants(NotificationVariant.LUMO_ERROR);
			}
		});
		save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		Button cancel = new Button("Cancel", e -> close());

		add(new FormLayout(name, email, status, credit));
		getFooter().add(cancel, save);
	}
}
