package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Invoice;

/**
 * Datastore-backed access to {@link Invoice}: the amounts behind the cards, paying and disputing, and what is derived
 * when an invoice is saved. Paged reads, lookups and saving come from {@link EntityService}.
 */
@Service
public class InvoiceService extends EntityService<Invoice> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty SUPPLIER = StringProperty.create("supplierName");
    public static final StringProperty SUPPLIER_REF = StringProperty.create("supplierRef");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final DataTarget<?> TARGET = DataTarget.named("invoice");

    public InvoiceService(Datastore datastore) {
        super(datastore, Invoice.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return NUMBER.desc();
    }

    @Override
    protected QueryFilter search(String text) {
        return SUPPLIER.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text))
                .or(SUPPLIER_REF.containsIgnoreCase(text));
    }

    /** Derives the total from the amount and the tax, before the invoice is saved. */
    @Override
    protected void beforeSave(Invoice invoice) {
        BigDecimal tax = invoice.getTaxPct() == null ? BigDecimal.ZERO : invoice.getTaxPct();
        invoice.setTotal(invoice.getAmount().multiply(BigDecimal.ONE.add(tax.movePointLeft(2)))
                .setScale(2, RoundingMode.HALF_UP));
        invoice.setLastActivity(Instant.now());
    }

    /** Sum of the totals of the invoices in a status. */
    public BigDecimal totalOf(String status) {
        return datastore.query(TARGET).filter(STATUS.eq(status)).stream(BeanProjection.of(Invoice.class))
                .map(Invoice::getTotal).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String nextNumber() {
        return "INV-2026-%04d".formatted(countNow(null) + 102);
    }

    /**
     * Marks a payable or disputed invoice as paid. Returns false, and changes nothing, for any other status.
     */
    @Transactional
    public boolean markPaid(Invoice invoice) {
        Invoice stored = entityManager().find(Invoice.class, invoice.getId());
        if (stored == null || !(stored.payable() || Invoice.STATUS_DISPUTED.equals(stored.getStatus()))) {
            return false;
        }
        changeStatus(stored, Invoice.STATUS_PAID);
        discardKeptFigures();
        return true;
    }

    /** Puts a payable invoice in dispute. Returns false, and changes nothing, for any other status. */
    @Transactional
    public boolean dispute(Invoice invoice) {
        Invoice stored = entityManager().find(Invoice.class, invoice.getId());
        if (stored == null || !stored.payable()) {
            return false;
        }
        changeStatus(stored, Invoice.STATUS_DISPUTED);
        discardKeptFigures();
        return true;
    }

    private static void changeStatus(Invoice stored, String status) {
        stored.setStatus(status);
        stored.setLastActivity(Instant.now());
    }
}
