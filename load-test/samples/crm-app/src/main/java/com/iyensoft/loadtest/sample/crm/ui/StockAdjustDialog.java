package com.iyensoft.loadtest.sample.crm.ui;

import com.iyensoft.loadtest.sample.crm.data.InventoryService;
import com.iyensoft.loadtest.sample.crm.data.InventoryService.AdjustOutcome;
import com.iyensoft.loadtest.sample.crm.data.Product;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.security.AuthenticationContext;

class StockAdjustDialog extends Dialog {

	static final int MAX_QUANTITY = 100_000;

	StockAdjustDialog(InventoryService service, AuthenticationContext auth, Product product, Runnable onSaved) {
		setHeaderTitle("Adjust stock: " + product.name());

		IntegerField quantity = new IntegerField("Quantity change");
		quantity.setHelperText("Negative to remove stock. In stock: " + product.stock());
		quantity.setMin(-MAX_QUANTITY);
		quantity.setMax(MAX_QUANTITY);
		quantity.setRequiredIndicatorVisible(true);
		Select<String> reason = new Select<>();
		reason.setLabel("Reason");
		reason.setItems(InventoryService.REASONS);
		reason.setValue(InventoryService.REASONS.get(0));

		Button save = new Button("Save", e -> {
			Integer q = quantity.getValue();
			if (q == null || q == 0 || Math.abs(q) > MAX_QUANTITY || quantity.isInvalid()) {
				quantity.setInvalid(true);
				quantity.setErrorMessage("Enter a non-zero change between -" + MAX_QUANTITY + " and " + MAX_QUANTITY);
				return;
			}
			String user = auth.getPrincipalName().orElseThrow();
			String sessionId = VaadinSession.getCurrent().getSession().getId();
			if (service.adjust(product, q, reason.getValue(), user, sessionId) == AdjustOutcome.ADJUSTED) {
				Notification.show("Stock updated").addThemeVariants(NotificationVariant.LUMO_SUCCESS);
				close();
				onSaved.run();
			} else {
				Notification.show("Not enough stock").addThemeVariants(NotificationVariant.LUMO_ERROR);
			}
		});
		save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		Button cancel = new Button("Cancel", e -> close());

		add(new FormLayout(quantity, reason));
		getFooter().add(cancel, save);
	}
}
