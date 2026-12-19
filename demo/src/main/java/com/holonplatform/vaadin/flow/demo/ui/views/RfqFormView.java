package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.data.entity.RequestForQuotation;
import java.util.List;
import com.holonplatform.vaadin.flow.demo.data.service.RfqService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** One class for "New RFQ" (no id) and "Edit RFQ" (with an id). Nine inputs, so the sheet host opens it. */
@PageTitle("RFQ")
@Route(value = "rfq/form/:id?", layout = DemoMainLayout.class)
public final class RfqFormView extends EntityFormView<RequestForQuotation> {

    private final RfqService service;

    public RfqFormView(RfqService service) {
        this.service = service;
    }

    @Override
    protected EntityFormDefinition<RequestForQuotation> defineShared() {
        return EntityFormDefinition.of(RequestForQuotation.class, RequestForQuotation::new, form -> form
                        .entityLabel("RFQ")
                        .returnToList("Requests for quotation", RfqListView.class)
                        .initialValues(r -> r.setStatus(RequestForQuotation.STATUS_DRAFT))
                        .formStep("Request", "What you are asking for",
                                s -> s.fields("title", "responseDeadline", "budget")
                                        .choices("currency", List.of("EUR", "USD", "GBP")))
                        .formStep("Supplier", "Who should answer",
                                s -> s.fields("supplierName", "contact", "email", "owner", "notes")))
                .resource("rfq")
                .load(id -> service.findById(Long.parseLong(id)))
                .pages(RfqFormView.class, RfqFormView.class)
                .save(r -> {
                    service.save(r);
                    return null;
                });
    }
}
