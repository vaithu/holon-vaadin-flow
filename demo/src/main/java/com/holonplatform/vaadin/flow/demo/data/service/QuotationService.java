package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QueryFunction;import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.Quotation;
import com.holonplatform.vaadin.flow.demo.data.entity.QuotationLine;
import com.holonplatform.vaadin.flow.demo.data.entity.QuotationModel;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Quotation}: lazy chunked reads, lookups, saving, sending and duplicating. Standalone
 * Spring service over {@link BeanDatastoreHelper}; the entity carries the mapping ({@code @DataPath},
 * {@code @Identifier}), the screens call the methods through method references.
 */
@Service
public class QuotationService {

    private static final String RESOURCE = "quotation";
    private static final long SUMMARY_TTL_NANOS = 5_000_000_000L;
    private static final QueryFunction.Count ID_COUNT = QuotationModel.ID.count();
    private static final QueryFunction.Sum<BigDecimal> TOTAL_SUM = QueryFunction.sum(QuotationModel.TOTAL);

    private Map<String, StatusTotal> summaryCache;
    private long summaryAt;

    private final BeanDatastoreHelper<Quotation> quotations;
    private final BeanDatastoreHelper<QuotationLine> quotationLines;
    private final DocumentLineService documentLines;
    private final Datastore datastore;

    public QuotationService(Datastore datastore, DocumentLineService documentLines) {
        this.quotations = BeanDatastoreHelper.of(datastore, Quotation.class);
        this.quotationLines = BeanDatastoreHelper.of(datastore, QuotationLine.class);
        this.documentLines = documentLines;
        this.datastore = datastore;
    }

    /** One chunk of rows in the order the list asks for (none by default, the id keeps paging stable); never counts. */
    @Transactional(readOnly = true)
    public Stream<Quotation> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return quotations.findStableSlice(limit, offset, withSearch(text, filter), sort).toList().stream();
    }

    /** Rows before the item in the list's order, by one count: scrolls the detail's list to the clicked row. */
    @Transactional(readOnly = true)
    public Integer positionOf(Quotation item, String text, QueryFilter filter, QuerySort sort) {
        long index = quotations.positionOf(item, withSearch(text, filter), sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = QuotationModel.CUSTOMER.containsIgnoreCase(text)
                .or(QuotationModel.NUMBER.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }
    /** Row count of a filter ({@code null} = all); only for the cards and summaries that show a number. */
    @Transactional(readOnly = true)
    public long count(QueryFilter filter) {
        if (filter == null) {
            return statusSummary().values().stream().mapToLong(StatusTotal::count).sum();
        }
        return quotations.count(filter);
    }

    /** Count and total of one status. */
    public record StatusTotal(long count, BigDecimal total) {
        public static final StatusTotal NONE = new StatusTotal(0, BigDecimal.ZERO);
    }

    /** Count and total per status in one grouped query: feeds the list header, subtitle and KPI cards. Cached briefly. */
    @Transactional(readOnly = true)
    public synchronized Map<String, StatusTotal> statusSummary() {
        long now = System.nanoTime();
        if (summaryCache != null && now - summaryAt < SUMMARY_TTL_NANOS) {
            return summaryCache;
        }
        Map<String, StatusTotal> result = new HashMap<>();
        datastore.query(com.holonplatform.core.beans.BeanDataTarget.of(Quotation.class)).aggregate(QuotationModel.STATUS)
                .list(QuotationModel.STATUS, ID_COUNT, TOTAL_SUM)
                .forEach(row -> result.put(row.getValue(QuotationModel.STATUS),
                        new StatusTotal(row.getValue(ID_COUNT) == null ? 0
                                : row.getValue(ID_COUNT),
                                row.getValue(TOTAL_SUM) == null ? BigDecimal.ZERO
                                        : row.getValue(TOTAL_SUM))));
        summaryCache = result;
        summaryAt = now;
        return result;
    }

    private synchronized void invalidateSummary() {
        summaryCache = null;
    }

    @Transactional(readOnly = true)
    public Optional<Quotation> findById(Long id) {
        return quotations.findOne(QuotationModel.ID.eq(id));
    }

    /** The first quotation as stored: what the detail screen shows when none is asked for. */
    @Transactional(readOnly = true)
    public Optional<Quotation> findFirst() {
        return quotations.findFirst();
    }

    /**
     * Saves a new or changed quotation and, when it was entered with line items, replaces its stored lines.
     * @throws SecurityException when the caller lacks {@code quotation:create} or {@code quotation:update}
     */
    @Transactional
    public Quotation save(Quotation quotation) {
        AccessPolicy.current().require(AccessPolicy.key(RESOURCE,
                quotation.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        List<DocumentLine> lines = quotation.getLines();
        derive(quotation);
        Quotation saved = quotations.save(quotation).getResult().orElse(quotation);
        invalidateSummary();
        if (lines != null) {
            documentLines.replace(DocumentLine.QUOTATION, saved.getNumber(), lines);
        }
        return saved;
    }

    /**
     * Derives the total from the subtotal, the discount and the tax. A quotation entered with line items already
     * carries the totals priced from its lines.
     */
    private static void derive(Quotation quotation) {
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

    /** The line items entered with the line editor, empty for a quotation without them. */
    @Transactional(readOnly = true)
    public List<DocumentLine> documentLines(String quotationNumber) {
        return documentLines.lines(DocumentLine.QUOTATION, quotationNumber);
    }

    /**
     * The lines to edit: the ones entered with the line editor, else the quotation's older simple lines converted
     * to them.
     */
    @Transactional(readOnly = true)
    public List<DocumentLine> editableLines(String quotationNumber) {
        List<DocumentLine> stored = documentLines(quotationNumber);
        if (!stored.isEmpty()) {
            return stored;
        }
        return lines(quotationNumber).stream().map(line -> {
            DocumentLine converted = new DocumentLine();
            converted.setItem(line.getDescription());
            converted.setQuantity(BigDecimal.valueOf(line.getQuantity()));
            converted.setRate(line.getUnitPrice());
            converted.setDiscountPct(line.getDiscountPct());
            return converted;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<QuotationLine> lines(String quotationNumber) {
        try (Stream<QuotationLine> rows = quotationLines.findAll(QuotationModel.LINE_NUMBER.eq(quotationNumber),
                QuotationModel.LINE_POSITION.asc())) {
            return rows.toList();
        }
    }

    @Transactional(readOnly = true)
    public String nextNumber() {
        return "Q-2026-%04d".formatted(quotations.count() + 1000 + 28);
    }

    /** Sends a draft. Returns false, and changes nothing, for a quotation that is not a draft. */
    @Transactional
    public boolean send(Quotation quotation) {
        Quotation stored = findById(quotation.getId()).orElse(null);
        if (stored == null || !Quotation.STATUS_DRAFT.equals(stored.getStatus())) {
            return false;
        }
        AccessPolicy.current().require(AccessPolicy.key(RESOURCE, AccessPolicy.UPDATE));
        stored.setStatus(Quotation.STATUS_SENT);
        stored.setLastActivity(Instant.now());
        quotations.update(stored);
        invalidateSummary();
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
            quotationLines.insert(next);
        }
        return saved;
    }
}
