package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.holonplatform.vaadin.flow.demo.data.service.SupplierService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** "New supplier": the steps and fields are declared here, the screen (desktop and phone) is the framework's. */
@PageTitle("New supplier — Purchasing")
@Route(value = "suppliers-new", layout = DemoMainLayout.class)
public final class SuppliersNewView extends EntityFormView<Supplier> {

    private final SupplierService service;

    public SuppliersNewView(SupplierService service) {
        this.service = service;
    }

    @Override
    protected EntityFormBuilder<Supplier> define() {
        return Components.entityForm(Supplier.class, Supplier::new)
                .entityLabel("supplier")
                .returnToList("Suppliers", SuppliersListView.class)
                .stepProgressLabel("Supplier")
                .initialValues(s -> {
                    s.setStatus(Supplier.STATUS_PENDING);
                    s.setPaymentTerms("Net 30");
                })
                .formStep("Company", "Who the supplier is",
                        s -> s.avatar().fields("name")
                                .choices("category", List.of("Raw materials", "Components", "Electronics",
                                        "Packaging", "Logistics", "Software", "Machinery", "Office")))
                .formStep("Contact", "Who to talk to and where they are",
                        s -> s.fields("contact", "email", "city", "country"))
                .formStep("Terms", "How they are paid and whether they can be used",
                        s -> s.choices("paymentTerms", List.of("Net 14", "Net 30", "Net 45", "Net 60"))
                                .choices("status", List.of(Supplier.STATUS_PENDING, Supplier.STATUS_ACTIVE,
                                        Supplier.STATUS_ON_HOLD)))
                .saveEntity(s -> {
                    if (service.existsByName(s.getName())) {
                        return "A supplier with this name already exists";
                    }
                    s.setNumber(service.nextNumber());
                    service.save(s);
                    return null;
                });
    }
}
