package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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
import com.holonplatform.vaadin.flow.demo.data.entity.PayrollRun;
import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link PayrollRun}: lazy chunked reads, counts, saving and the payslips computed from approved
 * timesheets. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class PayrollService {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final PathProperty<LocalDate> SHEET_WEEK = PathProperty.create("weekStart", LocalDate.class);
    private static final StringProperty SHEET_STATUS = StringProperty.create("status");
    private static final String RESOURCE = "payrollrun";

    private static final Map<String, BigDecimal> RATES = Map.of("Elena Lindqvist", new BigDecimal("60"),
            "Maria Schmidt", new BigDecimal("75"), "Tomas Brandt", new BigDecimal("55"));
    private static final BigDecimal DEFAULT_RATE = new BigDecimal("50");
    private static final BigDecimal REGULAR_HOURS = new BigDecimal("40");
    private static final BigDecimal OVERTIME_FACTOR = new BigDecimal("1.5");

    /** One employee's pay for a week. */
    public record Pay(String employee, BigDecimal hours, BigDecimal overtime, BigDecimal rate, BigDecimal gross) {
    }

    private final BeanDatastoreHelper<PayrollRun> runs;
    private final BeanDatastoreHelper<Timesheet> sheets;

    public PayrollService(Datastore datastore) {
        this.runs = BeanDatastoreHelper.of(datastore, PayrollRun.class);
        this.sheets = BeanDatastoreHelper.of(datastore, Timesheet.class);
    }

    /** One chunk of rows in the order the list asks for (newest number first by default); never counts. */
    public Stream<PayrollRun> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return runs.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NUMBER.desc() : sort)
                .toList().stream();
    }

    /** Rows before the run in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(PayrollRun item, String text, QueryFilter filter, QuerySort sort) {
        long index = runs.positionOf(item, withSearch(text, filter), sort == null ? NUMBER.desc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = NUMBER.containsIgnoreCase(text);
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? runs.count() : runs.count(filter);
    }

    public long count(String key, QueryFilter filter) {
        return count(filter);
    }

    public Optional<PayrollRun> findById(Long id) {
        return runs.findOne(IDENTIFIER.eq(id));
    }

    public Optional<PayrollRun> findFirst() {
        return runs.findStableSlice(1, 0, null, NUMBER.desc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code payrollrun:create} or {@code payrollrun:update} */
    @Transactional
    public PayrollRun save(PayrollRun run) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, run.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        run.setLastActivity(Instant.now());
        return runs.save(run).getResult().orElse(run);
    }

    public List<Pay> payslips(LocalDate weekStart) {
        return sheets.findAll(SHEET_WEEK.eq(weekStart).and(SHEET_STATUS.eq(Timesheet.STATUS_APPROVED)))
                .map(this::pay).toList();
    }

    private Pay pay(Timesheet t) {
        BigDecimal rate = RATES.getOrDefault(t.getEmployeeName(), DEFAULT_RATE);
        BigDecimal hours = t.getTotalHours();
        BigDecimal overtime = hours.subtract(REGULAR_HOURS).max(BigDecimal.ZERO);
        BigDecimal regular = hours.subtract(overtime);
        BigDecimal gross = regular.multiply(rate).add(overtime.multiply(rate).multiply(OVERTIME_FACTOR))
                .setScale(2, RoundingMode.HALF_UP);
        return new Pay(t.getEmployeeName(), hours, overtime, rate, gross);
    }

    @Transactional
    public boolean markPaid(PayrollRun run) {
        Optional<PayrollRun> stored = findById(run.getId());
        if (stored.isEmpty() || !PayrollRun.STATUS_DRAFT.equals(stored.get().getStatus())) {
            return false;
        }
        stored.get().setStatus(PayrollRun.STATUS_PAID);
        stored.get().setLastActivity(Instant.now());
        runs.save(stored.get());
        return true;
    }
}
