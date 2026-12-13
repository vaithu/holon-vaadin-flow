package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.MasterDetailAccent;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.EntityMasterDetailView;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.html.Span;

/**
 * Desktop Customers master-detail built directly on {@link EntityMasterDetailView}: the master row (chips, accent) and
 * the detail tabs are declared here, everything else is the shared master-detail shell. The phone screens are
 * {@link CustomersPhone}.
 */
final class CustomersDesktop extends EntityMasterDetailView<Customer> {

    private final transient CustomerService service;

    CustomersDesktop(CustomerService service) {
        super(Customer.class, "customer");
        this.service = service;
        configureMasterDetail(md -> md
                .withAccentColorProvider(CustomersDesktop::accent)
                .master(m -> m
                        .materialHeader(h -> h.headline("Customers"))
                        .chips(c -> c
                                .counter(service::count)
                                .all("All")
                                .chip("T1", CustomerService.TIER.eq("T1"))
                                .chip("T2", CustomerService.TIER.eq("T2"))
                                .chip("Trial", CustomerService.STATUS.eq(Customer.STATUS_TRIAL))
                                .chip("Onboarding", CustomerService.STATUS.eq(Customer.STATUS_ONBOARDING))
                                .chip("Overdue", CustomerService.OVERDUE_DAYS.gt(0))
                                .chip("Churn-risk", CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK)))
                        .listing(l -> l
                                .autoCreateColumns(false)
                                .columns("name", "region", "tier", "owner", "openAr", "status")
                                .search("Search by name, VAT, city, contact…")
                                .fetch((q, text, filter, sort) ->
                                        service.fetch(q.getOffset(), q.getLimit(), text, filter, sort)))
                        .selectionKey(Customer::getId))
                .lazyDetail(d -> {
                    Avatar avatar = Components.avatar("?").build();
                    Span name = new Span("Customer");
                    CustomersDetailPane pane = new CustomersDetailPane();
                    d.materialHeader(h -> h.leading(avatar).headline(name))
                            .withDetailSync(c -> {
                                avatar.setName(c.getName());
                                name.setText(c.getName());
                                pane.onItemSelected(c);
                            })
                            .content(pane);
                }));
    }

    private static String accent(Customer c) {
        if (c.getOverdueDays() > 0 || Customer.STATUS_CHURN_RISK.equals(c.getStatus())) {
            return MasterDetailAccent.DANGER.cssClass();
        }
        return Customer.STATUS_TRIAL.equals(c.getStatus()) ? MasterDetailAccent.WARNING.cssClass()
                : MasterDetailAccent.DEFAULT.cssClass();
    }

    @Override
    protected String itemId(Customer item) {
        return String.valueOf(item.getId());
    }

    @Override
    protected Optional<Customer> findItemById(String id) {
        return service.findById(Long.parseLong(id));
    }

    @Override
    protected Optional<Customer> findFirstItem() {
        return service.findFirst();
    }
}
