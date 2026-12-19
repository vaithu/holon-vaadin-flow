package com.holonplatform.vaadin.flow.demo.data.service;

import java.time.Year;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.RequestForQuotation;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link RequestForQuotation}: lazy chunked reads, counts, saving and the number given to a new
 * request. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class RfqService {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty TITLE = StringProperty.create("title");
    public static final StringProperty SUPPLIER = StringProperty.create("supplierName");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "rfq";

    private final BeanDatastoreHelper<RequestForQuotation> rfqs;
    private final java.util.function.Supplier<GroupedCounts> statusCounts;

    public RfqService(Datastore datastore) {
        this.statusCounts = () -> GroupedCounts.load(datastore, RequestForQuotation.class, STATUS);
        this.rfqs = BeanDatastoreHelper.of(datastore, RequestForQuotation.class);
    }

    /** One chunk of rows in the order the list asks for (newest number first by default); never counts. */
    public Stream<RequestForQuotation> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return rfqs.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NUMBER.desc() : sort)
                .toList().stream();
    }

    /** Rows before the request in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(RequestForQuotation item, String text, QueryFilter filter, QuerySort sort) {
        long index = rfqs.positionOf(item, withSearch(text, filter), sort == null ? NUMBER.desc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = NUMBER.containsIgnoreCase(text).or(TITLE.containsIgnoreCase(text))
                .or(SUPPLIER.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? rfqs.count() : rfqs.count(filter);
    }

    /** Count per status in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts statusCounts() {
        return statusCounts.get();
    }

    public Optional<RequestForQuotation> findById(Long id) {
        return rfqs.findOne(IDENTIFIER.eq(id));
    }

    public Optional<RequestForQuotation> findFirst() {
        return rfqs.findStableSlice(1, 0, null, NUMBER.desc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code rfq:create} or {@code rfq:update} */
    @Transactional
    public RequestForQuotation save(RequestForQuotation rfq) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, rfq.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        if (rfq.getNumber() == null || rfq.getNumber().isBlank()) {
            rfq.setNumber(nextNumber());
        }
        RequestForQuotation saved = rfqs.save(rfq).getResult().orElse(rfq);
        return saved;
    }

    private String nextNumber() {
        return "RFQ-" + Year.now().getValue() + "-" + (1000 + rfqs.count() + 1);
    }
}
