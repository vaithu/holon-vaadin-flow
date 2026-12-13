package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesInvoice;

/**
 * Datastore-backed access to {@link SalesInvoice}: its line items, the amounts behind the status cards and what is
 * derived when an invoice is saved. Paged reads, lookups and saving come from {@link EntityService}.
 */
@Service
public class SalesInvoiceService extends EntityService<SalesInvoice> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CUSTOMER = StringProperty.create("customerName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final StringProperty COUNTRY = StringProperty.create("country");

    private static final DataTarget<?> TARGET = DataTarget.named("salesinvoice");

    private final DocumentLineService documentLines;

    public SalesInvoiceService(Datastore datastore, DocumentLineService documentLines) {
        super(datastore, SalesInvoice.class, TARGET);
        this.documentLines = documentLines;
    }

    @Override
    protected QuerySort defaultSort() {
        return NUMBER.desc();
    }

    @Override
    protected QueryFilter search(String text) {
        return CUSTOMER.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
    }

    /** Fills in what an invoice entered without lines lacks, and moves a sent invoice past its due date to overdue. */
    @Override
    protected void beforeSave(SalesInvoice invoice) {
        invoice.setCurrency(DocumentLineService.currencyOf(invoice.getCountry()));
        if (invoice.getItemCount() == null) {
            invoice.setItemCount(0);
        }
        if (SalesInvoice.STATUS_SENT.equals(invoice.getStatus()) && invoice.getDueDate() != null
                && invoice.getDueDate().isBefore(LocalDate.now())) {
            invoice.setStatus(SalesInvoice.STATUS_OVERDUE);
        }
        invoice.setLastActivity(Instant.now());
    }

    /** Saves the invoice and, when it was entered with line items, replaces its stored lines. */
    @Override
    @Transactional
    public SalesInvoice save(SalesInvoice invoice) {
        List<DocumentLine> lines = invoice.getLines();
        SalesInvoice saved = super.save(invoice);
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
        return datastore.query(TARGET).filter(STATUS.eq(status).and(COUNTRY.eq(country)))
                .stream(BeanProjection.of(SalesInvoice.class)).map(SalesInvoice::getTotal).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String nextNumber() {
        return "INV-2026-%04d".formatted(countNow(null) + 101);
    }
}
