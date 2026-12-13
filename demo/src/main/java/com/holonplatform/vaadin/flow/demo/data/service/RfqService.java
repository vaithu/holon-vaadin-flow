package com.holonplatform.vaadin.flow.demo.data.service;

import java.time.Year;

import org.springframework.stereotype.Service;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.RequestForQuotation;

/**
 * Datastore-backed access to {@link RequestForQuotation}. Paged reads, lookups and saving come from
 * {@link EntityService}.
 */
@Service
public class RfqService extends EntityService<RequestForQuotation> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty TITLE = StringProperty.create("title");
    public static final StringProperty SUPPLIER = StringProperty.create("supplierName");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final DataTarget<?> TARGET = DataTarget.named("crmrfq");

    public RfqService(Datastore datastore) {
        super(datastore, RequestForQuotation.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return NUMBER.desc();
    }

    @Override
    protected QueryFilter search(String text) {
        return NUMBER.containsIgnoreCase(text).or(TITLE.containsIgnoreCase(text))
                .or(SUPPLIER.containsIgnoreCase(text));
    }

    @Override
    protected void beforeSave(RequestForQuotation rfq) {
        if (rfq.getNumber() == null || rfq.getNumber().isBlank()) {
            rfq.setNumber(nextNumber());
        }
    }

    @Override
    protected String resource() {
        return "rfq";
    }

    private String nextNumber() {
        String prefix = "RFQ-" + Year.now().getValue() + "-";
        long next = 1000 + count(null) + 1;
        return prefix + next;
    }
}
