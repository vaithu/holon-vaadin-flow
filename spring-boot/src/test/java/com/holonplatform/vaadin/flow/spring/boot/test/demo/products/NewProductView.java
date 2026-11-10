package com.holonplatform.vaadin.flow.spring.boot.test.demo.products;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.spring.boot.test.demo.customers.CrmLayout;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.ChecklistPanel;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;

/**
 * New product: one {@code EntityFormPanel} card bound to a draft, required-field checklist, native phone bar.
 */
@Route(value = "products-demo/new", layout = CrmLayout.class)
public class NewProductView extends Div {

	private final Product draft = new Product();

	public NewProductView() {
		addClassName("ep-page");
		setSizeFull();
		draft.setStatus("Draft");
		draft.setUnit("pcs");
		add(ResponsiveDiv.modeSwitch().desktop(this::desktop).mobile(this::mobile).fullHeight().build());
	}

	private Component desktop() {
		ChecklistPanel checklist = Components.checklistPanel();
		return Components.div().styleName("ep-newpage")
				.add(Components.header("New product")
						.breadcrumb(new BreadcrumbItem("CRM", ProductListView.class),
								new BreadcrumbItem("Products", ProductListView.class), new BreadcrumbItem("New product"))
						.heading("New product", HeadingLevel.H1)
						.suffix(StatusBadge.of("DRAFT", StatusBadge.Variant.WARNING))
						.subtitle("SKU is assigned on save")
						.secondaryAction("Cancel", null, this::cancel)
						.primaryAction("Create product", null, this::create)
						.styleName("ep-head")
						.build())
				.add(Components.div().styleName("ep-new")
						.add(Components.div().styleName("ep-new__form").add(form(checklist)).build())
						.add(Components.div().styleName("ep-new__aside")
								.add(Components.panel().header().prefix(VaadinIcon.CHECK_CIRCLE_O.create()).heading("Required to save")
										.add().content(checklist).card().build())
								.build())
						.build())
				.build();
	}

	private Component mobile() {
		return Components.div().styleName("ep-mobile").styleName("ep-mnew")
				.add(Components.header("New product")
						.back(this::cancel)
						.subtitle("CRM › Products › New")
						.iconAction(VaadinIcon.CHECK, "Create product", this::create)
						.styleName("ep-mbar").styleName("ep-mbar--crumb").styleName("ep-mbar--create")
						.build())
				.add(Components.div().styleName("ep-new__form").add(form(Components.checklistPanel())).build())
				.build();
	}

	private Component form(ChecklistPanel checklist) {
		checklist.addClassName("ep-checks");
		return Components.panel().header().prefix(VaadinIcon.PACKAGE.create()).heading("Product").add()
				.content(Components.entityFormPanel(Product.class)
				.autoLabels(true)
				.properties("name", "category", "supplier", "price", "unit", "stock", "reorderLevel", "warehouse",
						"description")
				.required("name", "Product name is required")
				.required("category", "Category is required")
				.required("price", "Price is required")
				.bind("category", Input.singleSelect(String.class).label("Category")
						.items(Products.all().stream().map(Product::getCategory).distinct().sorted().toArray(String[]::new))
						.fullWidth().build())
				.fullRow("name", "description")
				.responsiveSteps(s -> s.breakpoint("0", 1).breakpoint("600px", 3))
				.withBean(draft)
				.checklist(checklist)
				.noFooter()
				.build())
				.card().build();
	}

	private void create() {
		if (draft.getName() == null || draft.getName().isBlank() || draft.getCategory() == null || draft.getPrice() == null) {
			Components.notification().text("Fill in the required fields first").build().open();
			return;
		}
		UI.getCurrent().navigate("products-demo/" + Products.add(draft).getId());
	}

	private void cancel() {
		UI.getCurrent().navigate(ProductListView.class);
	}
}
