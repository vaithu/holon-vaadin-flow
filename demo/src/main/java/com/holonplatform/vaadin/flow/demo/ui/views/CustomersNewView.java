package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** CRM "New customer": the steps and fields are declared here, the screen (desktop and phone) is the framework's. */
@PageTitle("New customer — CRM")
@Route(value = "crm-customers-new", layout = DemoMainLayout.class)
public final class CustomersNewView extends EntityFormView<Customer> {

    static final String PERM_CREATE = "customer:CREATE";

    private final CustomerService service;

    public CustomersNewView(CustomerService service) {
        this.service = service;
    }

    @Override
    public void beforeEnter(com.vaadin.flow.router.BeforeEnterEvent event) {
        if (!AccessPolicy.current().permits(PERM_CREATE)) {
            event.forwardTo("");
            return;
        }
        super.beforeEnter(event);
    }

    @Override
    protected EntityFormBuilder<Customer> define() {
        return Components.entityForm(Customer.class, Customer::new)
                .entityLabel("customer")
                .returnToList("Customers", CustomersListView.class)
                .navigateToDetail(CustomersDetailView.class, Customer::getId)
                .stepProgressLabel("Profile")
                .initialValues(c -> {
                    c.setTier(Customer.TIER_GROWTH);
                    c.setStatus(Customer.STATUS_ONBOARDING);
                    c.setPaymentTerms("Net 30");
                })
                .formStep("Organization", "The legal entity you're adding",
                        s -> s.avatar().fields("name", "legalName", "industry").toggle("vip", "Key account"))
                .formStep("Address", "Where the customer is located", s -> s.fields("city", "region"))
                .formStep("Financial & tax", "Invoicing setup · required for bill generation",
                        s -> s.fields("vatId").choices("paymentTerms", List.of("Net 15", "Net 30", "Net 45", "Net 60")))
                .formStep("Assignment & plan", "Who's responsible and what tier",
                        s -> s.choices("tier", List.of(Customer.TIER_STRATEGIC, Customer.TIER_GROWTH, Customer.TIER_STANDARD))
                                .choices("status", List.of(Customer.STATUS_ONBOARDING, Customer.STATUS_ACTIVE,
                                        Customer.STATUS_TRIAL))
                                .fields("owner"))
                .saveEntity(c -> {
                    if (service.existsByName(c.getName())) {
                        return "A customer with this name already exists";
                    }
                    if (c.getLegalName() == null || c.getLegalName().isBlank()) {
                        c.setLegalName(c.getName());
                    }
                    c.setNumber(service.nextNumber());
                    c.setId(service.save(c).getId());
                    return null;
                });
    }
}
