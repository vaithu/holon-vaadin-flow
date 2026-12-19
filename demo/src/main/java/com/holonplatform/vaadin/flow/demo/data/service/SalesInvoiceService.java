package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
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
import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesInvoice;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link SalesInvoice}: lazy chunked reads, counts, saving with its line items and the amounts
 * behind the status cards. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class SalesInvoiceService {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CUSTOMER = StringProperty.create("customerName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final StringProperty COUNTRY = StringProperty.create("country");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "salesinvoice";

    private final BeanDatastoreHelper<SalesInvoice> invoices;
    private final DocumentLineService documentLines;
    private final java.util.function.Supplier<GroupedCounts> statusCounts;

    public SalesInvoiceService(Datastore datastore, DocumentLineService documentLines) {
        this.statusCounts = () -> GroupedCounts.load(datastore, SalesInvoice.class, STATUS);
        this.invoices = BeanDatastoreHelper.of(datastore, SalesInvoice.class);
        this.documentLines = documentLines;
    }

    /** One chunk of rows in the order the list asks for (newest number first by default); never counts. */
    public Stream<SalesInvoice> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return invoices.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NUMBER.desc() : sort)
                .toList().stream();
    }

    /** Rows before the invoice in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(SalesInvoice item, String text, QueryFilter filter, QuerySort sort) {
        long index = invoices.positionOf(item, withSearch(text, filter), sort == null ? NUMBER.desc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = CUSTOMER.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? invoices.count() : invoices.count(filter);
    }

    /** Count per status in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts statusCounts() {
        return statusCounts.get();
    }

    public Optional<SalesInvoice> findById(Long id) {
        return invoices.findOne(IDENTIFIER.eq(id));
    }

    public Optional<SalesInvoice> findFirst() {
        return invoices.findStableSlice(1, 0, null, NUMBER.desc()).findFirst();
    }

    /**
     * Fills in what an invoice entered without lines lacks, moves a sent invoice past its due date to overdue, saves
     * it and, when it was entered with line items, replaces its stored lines.
     *
     * @throws SecurityException when the caller lacks {@code salesinvoice:create} or {@code salesinvoice:update}
     */
    @Transactional
    public SalesInvoice save(SalesInvoice invoice) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, invoice.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        invoice.setCurrency(DocumentLineService.currencyOf(invoice.getCountry()));
        if (invoice.getItemCount() == null) {
            invoice.setItemCount(0);
        }
        if (SalesInvoice.STATUS_SENT.equals(invoice.getStatus()) && invoice.getDueDate() != null
                && invoice.getDueDate().isBefore(LocalDate.now())) {
            invoice.setStatus(SalesInvoice.STATUS_OVERDUE);
        }
        invoice.setLastActivity(Instant.now());
        List<DocumentLine> lines = invoice.getLines();
        SalesInvoice saved = invoices.save(invoice).getResult().orElse(invoice);
        if (lines != null) {
            documentLines.replace(DocumentLine.INVOICE, saved.getNumber(), lines);
        }
        return saved;
    }

    /** The line items of an invoice, in order. */
    public List<DocumentLine> lines(String invoiceNumber) {
        return documentLines.lines(DocumentLine.INVOICE, invoiceNumber);
    }

    /** Sum of the totals of the invoices in a status, in the currency of a country. */
    public BigDecimal totalOf(String status, String country) {
        return invoices.findAll(STATUS.eq(status).and(COUNTRY.eq(country))).map(SalesInvoice::getTotal)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String nextNumber() {
        return "INV-2026-%04d".formatted(invoices.count() + 101);
    }
}
