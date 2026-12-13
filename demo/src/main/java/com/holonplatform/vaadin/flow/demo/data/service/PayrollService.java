package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.PayrollRun;
import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;

/** Datastore-backed access to {@link PayrollRun}, and the pay of each employee for a week. */
@Service
public class PayrollService extends EntityService<PayrollRun> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final PathProperty<LocalDate> SHEET_WEEK = PathProperty.create("weekStart", LocalDate.class);
    private static final StringProperty SHEET_STATUS = StringProperty.create("status");
    private static final DataTarget<?> TARGET = DataTarget.named("crmpayrollrun");
    private static final DataTarget<?> SHEET_TARGET = DataTarget.named("crmtimesheet");

    /** Hourly rate by employee, a demo stand-in for an employee record. */
    private static final Map<String, BigDecimal> RATES = Map.of("Elena Lindqvist", new BigDecimal("60"),
            "Maria Schmidt", new BigDecimal("75"), "Tomas Brandt", new BigDecimal("55"));
    private static final BigDecimal DEFAULT_RATE = new BigDecimal("50");
    private static final BigDecimal REGULAR_HOURS = new BigDecimal("40");
    private static final BigDecimal OVERTIME_FACTOR = new BigDecimal("1.5");

    /** What one employee earns in a week: overtime beyond 40 hours is paid at 1.5 times the rate. */
    public record Pay(String employee, BigDecimal hours, BigDecimal overtime, BigDecimal rate, BigDecimal gross) {
    }

    public PayrollService(Datastore datastore) {
        super(datastore, PayrollRun.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return NUMBER.desc();
    }

    @Override
    protected QueryFilter search(String text) {
        return NUMBER.containsIgnoreCase(text);
    }

    @Override
    protected void beforeSave(PayrollRun run) {
        run.setLastActivity(Instant.now());
    }

    /** The pay of every employee with an approved timesheet in the week of a run. */
    public List<Pay> payslips(LocalDate weekStart) {
        return datastore.query(SHEET_TARGET).filter(SHEET_WEEK.eq(weekStart).and(SHEET_STATUS.eq(Timesheet.STATUS_APPROVED)))
                .stream(BeanProjection.of(Timesheet.class)).map(this::pay).toList();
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

    /** Marks a draft run as paid. Returns false, and changes nothing, for a run that is not a draft. */
    @Transactional
    public boolean markPaid(PayrollRun run) {
        PayrollRun stored = entityManager().find(PayrollRun.class, run.getId());
        if (stored == null || !PayrollRun.STATUS_DRAFT.equals(stored.getStatus())) {
            return false;
        }
        stored.setStatus(PayrollRun.STATUS_PAID);
        stored.setLastActivity(Instant.now());
        discardKeptFigures();
        return true;
    }
}
