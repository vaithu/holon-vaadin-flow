package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.Quotation;
import com.holonplatform.vaadin.flow.demo.data.service.DocumentLineService;
import com.holonplatform.vaadin.flow.demo.data.service.QuotationService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.lines.PricingResult;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** CRM "New quotation": the steps and fields are declared here, the screen (desktop and phone) is the framework's. */
@PageTitle("New quotation — CRM")
@Route(value = "quotations-new", layout = DemoMainLayout.class)
public final class QuotationsNewView extends EntityFormView<Quotation> {

    public QuotationsNewView(QuotationService service, DocumentLineService lines) {
        super(definition(service, lines));
    }

    static EntityFormBuilder<Quotation> definition(QuotationService service, DocumentLineService lines) {
        return Components.entityForm(Quotation.class, Quotation::new)
                .label("quotation")
                .list(QuotationsListView.definition(service))
                .progressLabel("Quotation")
                .defaults(q -> {
                    q.setStatus(Quotation.STATUS_DRAFT);
                    q.setIssueDate(LocalDate.now());
                    q.setValidUntil(LocalDate.now().plusDays(30));
                    q.setCountry("DE");
                    q.setPlaceOfSupply("INTRA");
                    q.setCurrency(DocumentLineService.currencyOf("DE"));
                    q.setPaymentTerms("Net 30");
                    q.setSubtotal(BigDecimal.ZERO);
                    q.setDiscountPct(BigDecimal.ZERO);
                    q.setTaxPct(BigDecimal.ZERO);
                })
                .step("Customer", "Who the offer is for and where it is supplied",
                        s -> s.avatar().fields("customerName", "contact", "email")
                                .choices("country", List.of("IN", "DE", "US"))
                                .choices("placeOfSupply", List.of("INTRA", "INTER"))
                                .label("placeOfSupply", "Place of supply (India)"))
                .step("Validity & terms", "When it expires and how it is paid",
                        s -> s.fields("issueDate", "validUntil")
                                .choices("paymentTerms", List.of("Net 14", "Net 30", "Net 45", "Net 60")))
                .step("Items", "The columns, taxes and discounts follow the country and the customer",
                        s -> s.lines(lines::editor,
                                q -> DocumentLineService.context(DocumentLine.QUOTATION, q.getCountry(),
                                        q.getPlaceOfSupply(), q.getCustomerName(), q.getIssueDate()),
                                (q, editor) -> {
                                    PricingResult result = editor.getResult();
                                    q.setLines(lines.toLines(editor));
                                    q.setCurrency(DocumentLineService.currencyOf(q.getCountry()));
                                    q.setSubtotal(result.gross());
                                    q.setDiscountPct(DocumentLineService.discountPercent(result));
                                    q.setTaxPct(DocumentLineService.taxPercent(result));
                                    q.setTotal(result.total());
                                    q.setItemCount(editor.getLines().size());
                                }))
                .step("Assignment", "Who owns the offer and any internal note",
                        s -> s.fields("owner", "notes"))
                .save(q -> {
                    q.setNumber(service.nextNumber());
                    service.save(q);
                    return null;
                });
    }
}
