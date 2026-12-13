package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import java.math.BigDecimal;
import java.time.Instant;

import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrder;
import com.holonplatform.vaadin.flow.demo.data.service.SalesOrderService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** "New sales order": steps and fields are declared here, the screen (desktop and phone) is the framework's. */
@PageTitle("New sales order")
@Route(value = "sales-orders-new", layout = DemoMainLayout.class)
public final class SalesOrderNewView extends EntityFormView<SalesOrder> {

    public SalesOrderNewView(SalesOrderService service) {
        super(definition(service));
    }

    static EntityFormBuilder<SalesOrder> definition(SalesOrderService service) {
        return Components.entityForm(SalesOrder.class, SalesOrder::new)
                .label("order")
                .list(SalesOrdersListView.definition(service))
                .progressLabel("Order")
                .defaults(o -> {
                    o.setStatus(SalesOrder.STATUS_NEW);
                    o.setOrderedAt(Instant.now());
                    o.setCurrency("EUR");
                    o.setSubtotal(BigDecimal.ZERO);
                    o.setDiscount(BigDecimal.ZERO);
                    o.setDelivery(BigDecimal.ZERO);
                    o.setTaxPct(new BigDecimal("19"));
                })
                .step("Customer", "Who is ordering",
                        s -> s.avatar().fields("customerName", "contact", "email", "phone"))
                .step("Pricing", "Amounts before the lines are added",
                        s -> s.fields("subtotal", "discount", "delivery", "taxPct"))
                .step("Notes", "Anything the warehouse should know", s -> s.fields("notes"))
                .save(o -> {
                    o.setNumber(service.nextNumber());
                    service.save(o);
                    return null;
                });
    }
}
