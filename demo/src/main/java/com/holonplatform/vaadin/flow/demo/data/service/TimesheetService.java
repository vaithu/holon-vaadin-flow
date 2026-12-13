package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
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
import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;
import com.holonplatform.vaadin.flow.demo.data.entity.TimesheetEntry;

/** Datastore-backed access to {@link Timesheet} and the project hours of each week. */
@Service
public class TimesheetService extends EntityService<Timesheet> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty EMPLOYEE = StringProperty.create("employeeName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final StringProperty ENTRY_NUMBER = StringProperty.create("timesheetNumber");
    public static final PathProperty<Integer> ENTRY_POSITION = PathProperty.create("position", Integer.class);

    private static final DataTarget<?> TARGET = DataTarget.named("crmtimesheet");
    private static final DataTarget<?> ENTRY_TARGET = DataTarget.named("crmtimesheetentry");

    /** The projects an employee can book on, by key. */
    public static final Map<String, String> PROJECTS = projects();

    public TimesheetService(Datastore datastore) {
        super(datastore, Timesheet.class, TARGET);
    }

    private static Map<String, String> projects() {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("HLX-100", "Helix Robotics rollout");
        p.put("LMN-210", "Lumen Health integration");
        p.put("INT-001", "Internal and admin");
        p.put("TRN-050", "Training");
        p.put("SUP-300", "Customer support");
        return p;
    }

    @Override
    protected QuerySort defaultSort() {
        return NUMBER.desc();
    }

    @Override
    protected QueryFilter search(String text) {
        return EMPLOYEE.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
    }

    @Override
    protected void beforeSave(Timesheet timesheet) {
        if (timesheet.getHours() != null) {
            BigDecimal total = BigDecimal.ZERO;
            for (BigDecimal[] week : timesheet.getHours().values()) {
                for (BigDecimal h : week) {
                    if (h != null) {
                        total = total.add(h);
                    }
                }
            }
            timesheet.setTotalHours(total);
        }
        timesheet.setLastActivity(Instant.now());
    }

    @Override
    @Transactional
    public Timesheet save(Timesheet timesheet) {
        Map<String, BigDecimal[]> hours = timesheet.getHours();
        Timesheet saved = super.save(timesheet);
        if (hours != null) {
            entityManager().createQuery("delete from crmtimesheetentry e where e.timesheetNumber = :n")
                    .setParameter("n", saved.getNumber()).executeUpdate();
            int position = 0;
            for (Map.Entry<String, BigDecimal[]> row : hours.entrySet()) {
                TimesheetEntry entry = new TimesheetEntry();
                entry.setTimesheetNumber(saved.getNumber());
                entry.setPosition(position++);
                entry.setProjectKey(row.getKey());
                entry.fillWeek(row.getValue());
                entityManager().persist(entry);
            }
        }
        return saved;
    }

    /** The project hours of a timesheet, by project key in the order they were entered. */
    public Map<String, BigDecimal[]> hours(String number) {
        Map<String, BigDecimal[]> result = new LinkedHashMap<>();
        for (TimesheetEntry e : entries(number)) {
            result.put(e.getProjectKey(), e.week());
        }
        return result;
    }

    public List<TimesheetEntry> entries(String number) {
        return datastore.query(ENTRY_TARGET).filter(ENTRY_NUMBER.eq(number)).sort(ENTRY_POSITION.asc())
                .stream(BeanProjection.of(TimesheetEntry.class)).toList();
    }

    public String nextNumber() {
        return "TS-2026-%04d".formatted(countNow(null) + 1001);
    }

    /** Moves a timesheet to a new status, returns false when it was not in the expected one. */
    @Transactional
    public boolean transition(Timesheet timesheet, String from, String to, String approver) {
        Timesheet stored = entityManager().find(Timesheet.class, timesheet.getId());
        if (stored == null || !from.equals(stored.getStatus())) {
            return false;
        }
        stored.setStatus(to);
        if (approver != null) {
            stored.setApprover(approver);
        }
        stored.setLastActivity(Instant.now());
        discardKeptFigures();
        return true;
    }
}
