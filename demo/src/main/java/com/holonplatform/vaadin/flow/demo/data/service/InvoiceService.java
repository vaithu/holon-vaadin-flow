package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.beans.BeanDataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QueryFunction;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Invoice;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Invoice} (supplier invoices): lazy chunked reads, counts, saving, the amounts behind the
 * status cards and paying or disputing an invoice. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class InvoiceService {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty SUPPLIER = StringProperty.create("supplierName");
    public static final StringProperty SUPPLIER_REF = StringProperty.create("supplierRef");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "invoice";

    private static final PathProperty<BigDecimal> TOTAL = PathProperty.create("total", BigDecimal.class);
    private static final QueryFunction.Count ID_COUNT = IDENTIFIER.count();
    private static final QueryFunction.Sum<BigDecimal> TOTAL_SUM = QueryFunction.sum(TOTAL);
    private static final long SUMMARY_TTL_NANOS = 5_000_000_000L;

    private final BeanDatastoreHelper<Invoice> invoices;
    private final Datastore datastore;
    private Map<String, StatusTotal> summaryCache;
    private long summaryAt;

    public InvoiceService(Datastore datastore) {
        this.datastore = datastore;
        this.invoices = BeanDatastoreHelper.of(datastore, Invoice.class);
    }

    /** Count and total of one status. */
    public record StatusTotal(long count, BigDecimal total) {
    }

    /** Count and total per status in one grouped query, cached briefly: feeds the subtitle and the KPI cards. */
    public synchronized Map<String, StatusTotal> statusSummary() {
        long now = System.nanoTime();
        if (summaryCache != null && now - summaryAt < SUMMARY_TTL_NANOS) {
            return summaryCache;
        }
        Map<String, StatusTotal> result = new HashMap<>();
        datastore.query(BeanDataTarget.of(Invoice.class)).aggregate(STATUS).list(STATUS, ID_COUNT, TOTAL_SUM)
                .forEach(row -> result.put(row.getValue(STATUS),
                        new StatusTotal(row.getValue(ID_COUNT) == null ? 0 : row.getValue(ID_COUNT),
                                row.getValue(TOTAL_SUM) == null ? BigDecimal.ZERO : row.getValue(TOTAL_SUM))));
        summaryCache = result;
        summaryAt = now;
        return result;
    }

    private synchronized void invalidateSummary() {
        summaryCache = null;
    }

    /** One chunk of rows in the order the list asks for (newest number first by default); never counts. */
    public Stream<Invoice> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return invoices.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NUMBER.desc() : sort)
                .toList().stream();
    }

    /** Rows before the invoice in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(Invoice item, String text, QueryFilter filter, QuerySort sort) {
        long index = invoices.positionOf(item, withSearch(text, filter), sort == null ? NUMBER.desc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = SUPPLIER.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text))
                .or(SUPPLIER_REF.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? invoices.count() : invoices.count(filter);
    }

    /** Count per status in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts statusCounts() {
        Map<String, Long> counts = new HashMap<>();
        statusSummary().forEach((status, summary) -> counts.put(status, summary.count()));
        return GroupedCounts.of(counts);
    }

    public Optional<Invoice> findById(Long id) {
        return invoices.findOne(IDENTIFIER.eq(id));
    }

    public Optional<Invoice> findFirst() {
        return invoices.findStableSlice(1, 0, null, NUMBER.desc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code invoice:create} or {@code invoice:update} */
    @Transactional
    public Invoice save(Invoice invoice) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, invoice.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        BigDecimal tax = invoice.getTaxPct() == null ? BigDecimal.ZERO : invoice.getTaxPct();
        invoice.setTotal(invoice.getAmount().multiply(BigDecimal.ONE.add(tax.movePointLeft(2))).setScale(2,
                RoundingMode.HALF_UP));
        invoice.setLastActivity(Instant.now());
        Invoice saved = invoices.save(invoice).getResult().orElse(invoice);
        invalidateSummary();
        return saved;
    }

    /** Sum of the totals of the invoices in a status. */
    public BigDecimal totalOf(String status) {
        StatusTotal summary = statusSummary().get(status);
        return summary == null ? BigDecimal.ZERO : summary.total();
    }

    public String nextNumber() {
        return "INV-2026-%04d".formatted(invoices.count() + 102);
    }

    @Transactional
    public boolean markPaid(Invoice invoice) {
        Optional<Invoice> stored = findById(invoice.getId());
        if (stored.isEmpty() || !(stored.get().payable() || Invoice.STATUS_DISPUTED.equals(stored.get().getStatus()))) {
            return false;
        }
        changeStatus(stored.get(), Invoice.STATUS_PAID);
        return true;
    }

    @Transactional
    public boolean dispute(Invoice invoice) {
        Optional<Invoice> stored = findById(invoice.getId());
        if (stored.isEmpty() || !stored.get().payable()) {
            return false;
        }
        changeStatus(stored.get(), Invoice.STATUS_DISPUTED);
        return true;
    }

    private void changeStatus(Invoice stored, String status) {
        stored.setStatus(status);
        stored.setLastActivity(Instant.now());
        invoices.save(stored);
        invalidateSummary();
    }
}
