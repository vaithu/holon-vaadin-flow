package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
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
import com.vaadin.flow.router.RouteAlias;

/** CRM "New / Edit quotation": one view, the id (none = create) decides. The screen is the framework's. */
@PageTitle("Quotation — CRM")
@Route(value = "quotations/new", layout = DemoMainLayout.class)
@RouteAlias(value = QuotationsFormView.EDIT_PATH, layout = DemoMainLayout.class)
public final class QuotationsFormView extends EntityFormView<Quotation> {

    static final String EDIT_PATH = "quotations/:id/edit";

    private final QuotationService service;
    private final DocumentLineService lines;

    public QuotationsFormView(QuotationService service, DocumentLineService lines) {
        this.service = service;
        this.lines = lines;
    }

    @Override
    protected EntityFormDefinition<Quotation> defineShared() {
        return EntityFormDefinition.of(Quotation.class, Quotation::new, this::declare)
                .resource("quotations")
                .load(id -> service.findById(Long.parseLong(id)))
                .pages(QuotationsFormView.class, QuotationsFormView.class)
                .editPath(EDIT_PATH)
                .save(q -> {
                    if (q.getNumber() == null) {
                        q.setNumber(service.nextNumber());
                    }
                    q.setId(service.save(q).getId());
                    return null;
                });
    }

    private void declare(EntityFormBuilder<Quotation> form) {
        form
                .entityLabel("quotation")
                .returnToList("Quotations", QuotationsListView.class)
                .navigateToDetail(QuotationDetailView.class, Quotation::getId)
                .stepProgressLabel("Quotation")
                .initialValues(q -> {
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
                .formStep("Customer", "Who the offer is for and where it is supplied",
                        s -> s.avatar().fields("customerName", "contact", "email")
                                .choices("country", List.of("IN", "DE", "US"))
                                .choices("placeOfSupply", List.of("INTRA", "INTER"))
                                .label("placeOfSupply", "Place of supply (India)"))
                .formStep("Validity & terms", "When it expires and how it is paid",
                        s -> s.fields("issueDate", "validUntil")
                                .choices("paymentTerms", List.of("Net 14", "Net 30", "Net 45", "Net 60")))
                .formStep("Items", "The columns, taxes and discounts follow the country and the customer",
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
                                },
                                (q, editor) -> {
                                    if (q.getNumber() != null) {
                                        lines.load(editor, service.editableLines(q.getNumber()));
                                    }
                                }))
                .formStep("Assignment", "Who owns the offer and any internal note",
                        s -> s.fields("owner", "notes"));
    }
}
