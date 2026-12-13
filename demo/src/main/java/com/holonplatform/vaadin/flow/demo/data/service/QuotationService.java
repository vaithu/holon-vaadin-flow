package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.Quotation;
import com.holonplatform.vaadin.flow.demo.data.entity.QuotationLine;

/**
 * Datastore-backed access to {@link Quotation}: the line items of a quotation, the amounts behind the pipeline cards,
 * sending and duplicating, and what is derived when a quotation is saved. Paged reads, lookups and saving come from
 * {@link EntityService}.
 */
@Service
public class QuotationService extends EntityService<Quotation> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CUSTOMER = StringProperty.create("customerName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final StringProperty LINE_NUMBER = StringProperty.create("quotationNumber");
    public static final PathProperty<Integer> LINE_POSITION = PathProperty.create("position", Integer.class);

    private static final DataTarget<?> TARGET = DataTarget.named("crmquotation");
    private static final DataTarget<?> LINE_TARGET = DataTarget.named("crmquotationline");

    private final DocumentLineService documentLines;

    public QuotationService(Datastore datastore, DocumentLineService documentLines) {
        super(datastore, Quotation.class, TARGET);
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

    /**
     * Derives the total from the subtotal, the discount and the tax, before the quotation is saved. A quotation
     * entered with line items already carries the totals priced from its lines.
     */
    @Override
    protected void beforeSave(Quotation quotation) {
        if (quotation.getLines() == null) {
            BigDecimal discount = quotation.getDiscountPct() == null ? BigDecimal.ZERO : quotation.getDiscountPct();
            BigDecimal tax = quotation.getTaxPct() == null ? BigDecimal.ZERO : quotation.getTaxPct();
            quotation.setTotal(quotation.getSubtotal().multiply(BigDecimal.ONE.subtract(discount.movePointLeft(2)))
                    .multiply(BigDecimal.ONE.add(tax.movePointLeft(2))).setScale(2, RoundingMode.HALF_UP));
        }
        if (quotation.getItemCount() == null) {
            quotation.setItemCount(0);
        }
        quotation.setLastActivity(Instant.now());
    }

    /** Saves the quotation and, when it was entered with line items, replaces its stored lines. */
    @Override
    @Transactional
    public Quotation save(Quotation quotation) {
        List<DocumentLine> lines = quotation.getLines();
        Quotation saved = super.save(quotation);
        if (lines != null) {
            documentLines.replace(DocumentLine.QUOTATION, saved.getNumber(), lines);
        }
        return saved;
    }

    /** The line items entered with the line editor, empty for a quotation without them. */
    public List<DocumentLine> documentLines(String quotationNumber) {
        return documentLines.lines(DocumentLine.QUOTATION, quotationNumber);
    }

    /** Sum of the totals of the quotations in a status. */
    public BigDecimal totalOf(String status) {
        return datastore.query(TARGET).filter(STATUS.eq(status)).stream(BeanProjection.of(Quotation.class))
                .map(Quotation::getTotal).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<QuotationLine> lines(String quotationNumber) {
        return datastore.query(LINE_TARGET).filter(LINE_NUMBER.eq(quotationNumber)).sort(LINE_POSITION.asc())
                .stream(BeanProjection.of(QuotationLine.class)).toList();
    }

    public String nextNumber() {
        return "Q-2026-%04d".formatted(countNow(null) + 1000 + 28);
    }

    /** Sends a draft. Returns false, and changes nothing, for a quotation that is not a draft. */
    @Transactional
    public boolean send(Quotation quotation) {
        Quotation stored = entityManager().find(Quotation.class, quotation.getId());
        if (stored == null || !Quotation.STATUS_DRAFT.equals(stored.getStatus())) {
            return false;
        }
        stored.setStatus(Quotation.STATUS_SENT);
        stored.setLastActivity(Instant.now());
        discardKeptFigures();
        return true;
    }

    /** A new draft with the same customer, terms and lines, valid for 30 days from today. */
    @Transactional
    public Quotation duplicate(Quotation source) {
        Quotation copy = new Quotation();
        copy.setNumber(nextNumber());
        copy.setCustomerName(source.getCustomerName());
        copy.setContact(source.getContact());
        copy.setEmail(source.getEmail());
        copy.setStatus(Quotation.STATUS_DRAFT);
        copy.setIssueDate(java.time.LocalDate.now());
        copy.setValidUntil(java.time.LocalDate.now().plusDays(30));
        copy.setCurrency(source.getCurrency());
        copy.setPaymentTerms(source.getPaymentTerms());
        copy.setOwner(source.getOwner());
        copy.setSubtotal(source.getSubtotal());
        copy.setDiscountPct(source.getDiscountPct());
        copy.setTaxPct(source.getTaxPct());
        copy.setItemCount(source.getItemCount());
        copy.setNotes(source.getNotes());
        Quotation saved = save(copy);
        for (QuotationLine line : lines(source.getNumber())) {
            QuotationLine next = new QuotationLine();
            next.setQuotationNumber(saved.getNumber());
            next.setPosition(line.getPosition());
            next.setDescription(line.getDescription());
            next.setQuantity(line.getQuantity());
            next.setUnitPrice(line.getUnitPrice());
            next.setDiscountPct(line.getDiscountPct());
            entityManager().persist(next);
        }
        return saved;
    }
}
