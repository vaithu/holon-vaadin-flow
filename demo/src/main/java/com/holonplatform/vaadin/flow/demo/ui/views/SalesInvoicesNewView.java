package com.holonplatform.vaadin.flow.demo.ui.views;

import java.time.LocalDate;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesInvoice;
import com.holonplatform.vaadin.flow.demo.data.service.DocumentLineService;
import com.holonplatform.vaadin.flow.demo.data.service.SalesInvoiceService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.iyensoft.vaadin.flow.lines.PricingResult;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * "New invoice": the line columns, taxes and discounts come from the configuration tables and follow the country, the
 * place of supply and the customer entered in the first step.
 */
@PageTitle("New invoice — CRM")
@Route(value = "sales-invoices-new", layout = DemoMainLayout.class)
public final class SalesInvoicesNewView extends EntityFormView<SalesInvoice> {

    public SalesInvoicesNewView(SalesInvoiceService service, DocumentLineService lines) {
        super(definition(service, lines));
    }

    static EntityFormBuilder<SalesInvoice> definition(SalesInvoiceService service, DocumentLineService lines) {
        return Components.entityForm(SalesInvoice.class, SalesInvoice::new)
                .label("invoice")
                .list(SalesInvoicesListView.definition(service))
                .progressLabel("Invoice")
                .defaults(i -> {
                    i.setStatus(SalesInvoice.STATUS_DRAFT);
                    i.setIssueDate(LocalDate.now());
                    i.setDueDate(LocalDate.now().plusDays(30));
                    i.setCountry("IN");
                    i.setPlaceOfSupply("INTRA");
                    i.setCurrency(DocumentLineService.currencyOf("IN"));
                    i.setPaymentTerms("Net 30");
                })
                .step("Customer", "Who is billed and where the goods or services are supplied",
                        s -> s.avatar().fields("customerName", "poNumber")
                                .choices("country", List.of("IN", "DE", "US"))
                                .choices("placeOfSupply", List.of("INTRA", "INTER"))
                                .label("poNumber", "PO number")
                                .label("placeOfSupply", "Place of supply (India)"))
                .step("Dates & terms", "When it was issued and when it is due",
                        s -> s.fields("issueDate", "dueDate")
                                .choices("paymentTerms", List.of("Net 14", "Net 30", "Net 45", "Net 60")))
                .step("Items", "The columns, taxes and discounts follow the country and the customer",
                        s -> s.lines(lines::editor,
                                i -> DocumentLineService.context(DocumentLine.INVOICE, i.getCountry(),
                                        i.getPlaceOfSupply(), i.getCustomerName(), i.getIssueDate()),
                                (i, editor) -> {
                                    PricingResult result = editor.getResult();
                                    i.setLines(lines.toLines(editor));
                                    i.setGross(result.gross());
                                    i.setDiscount(result.lineDiscount().add(result.documentDiscount()));
                                    i.setTax(result.tax());
                                    i.setTotal(result.total());
                                    i.setItemCount(editor.getLines().size());
                                }))
                .step("Notes", "Shown on the invoice",
                        s -> s.fields("notes"))
                .save(i -> {
                    i.setNumber(service.nextNumber());
                    service.save(i);
                    return null;
                });
    }
}
