package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Invoice;
import com.holonplatform.vaadin.flow.demo.data.service.InvoiceService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** "New invoice": the steps and fields are declared here, the screen (desktop and phone) is the framework's. */
@PageTitle("New invoice — Purchasing")
@Route(value = "invoices-new", layout = DemoMainLayout.class)
public final class InvoicesNewView extends EntityFormView<Invoice> {

    public InvoicesNewView(InvoiceService service) {
        super(definition(service));
    }

    static EntityFormBuilder<Invoice> definition(InvoiceService service) {
        return Components.entityForm(Invoice.class, Invoice::new)
                .label("invoice")
                .list(InvoicesListView.definition(service))
                .progressLabel("Invoice")
                .defaults(i -> {
                    i.setStatus(Invoice.STATUS_DRAFT);
                    i.setIssueDate(LocalDate.now());
                    i.setDueDate(LocalDate.now().plusDays(30));
                    i.setCurrency("EUR");
                    i.setAmount(BigDecimal.ZERO);
                    i.setTaxPct(new BigDecimal("19"));
                })
                .step("Supplier", "Who sent the invoice", s -> s.fields("supplierName", "supplierRef")
                        .label("supplierName", "Supplier").label("supplierRef", "Supplier reference"))
                .step("Dates", "When it was issued and when it falls due", s -> s.fields("issueDate", "dueDate"))
                .step("Amounts", "The net amount and the tax",
                        s -> s.choices("currency", List.of("EUR", "USD", "GBP", "CHF"))
                                .fields("amount", "taxPct").label("taxPct", "Tax %"))
                .step("Notes", "Anything the approver should know", s -> s.fields("notes"))
                .save(i -> {
                    i.setNumber(service.nextNumber());
                    service.save(i);
                    return null;
                });
    }
}
