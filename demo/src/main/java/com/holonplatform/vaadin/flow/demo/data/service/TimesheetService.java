package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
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
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;
import com.holonplatform.vaadin.flow.demo.data.entity.TimesheetEntry;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Timesheet}: lazy chunked reads, counts, saving with its weekly hours and the approval
 * transitions. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class TimesheetService {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty EMPLOYEE = StringProperty.create("employeeName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final StringProperty ENTRY_NUMBER = StringProperty.create("timesheetNumber");
    public static final PathProperty<Integer> ENTRY_POSITION = PathProperty.create("position", Integer.class);

    /** Projects an employee can book hours on, by key. */
    public static final Map<String, String> PROJECTS = projects();

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "timesheet";

    private final Datastore datastore;
    private final BeanDatastoreHelper<Timesheet> sheets;
    private final BeanDatastoreHelper<TimesheetEntry> entries;
    private final java.util.function.Supplier<GroupedCounts> statusCounts;

    public TimesheetService(Datastore datastore) {
        this.datastore = datastore;
        this.statusCounts = () -> GroupedCounts.load(datastore, Timesheet.class, STATUS);
        this.sheets = BeanDatastoreHelper.of(datastore, Timesheet.class);
        this.entries = BeanDatastoreHelper.of(datastore, TimesheetEntry.class);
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

    /** One chunk of rows in the order the list asks for (newest number first by default); never counts. */
    public Stream<Timesheet> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return sheets.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NUMBER.desc() : sort)
                .toList().stream();
    }

    /** Rows before the timesheet in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(Timesheet item, String text, QueryFilter filter, QuerySort sort) {
        long index = sheets.positionOf(item, withSearch(text, filter), sort == null ? NUMBER.desc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = EMPLOYEE.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? sheets.count() : sheets.count(filter);
    }

    /** Count per status in one grouped query: feeds the KPI cards. */
    public GroupedCounts statusCounts() {
        return statusCounts.get();
    }

    public Optional<Timesheet> findById(Long id) {
        return sheets.findOne(IDENTIFIER.eq(id));
    }

    public Optional<Timesheet> findFirst() {
        return sheets.findStableSlice(1, 0, null, NUMBER.desc()).findFirst();
    }

    /**
     * Totals the hours, saves the timesheet and, when it was entered with hours, replaces its stored entries.
     *
     * @throws SecurityException when the caller lacks {@code timesheet:create} or {@code timesheet:update}
     */
    @Transactional
    public Timesheet save(Timesheet timesheet) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, timesheet.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        Map<String, BigDecimal[]> hours = timesheet.getHours();
        if (hours != null) {
            BigDecimal total = BigDecimal.ZERO;
            for (BigDecimal[] week : hours.values()) {
                for (BigDecimal h : week) {
                    if (h != null) {
                        total = total.add(h);
                    }
                }
            }
            timesheet.setTotalHours(total);
        }
        timesheet.setLastActivity(Instant.now());
        Timesheet saved = sheets.save(timesheet).getResult().orElse(timesheet);
        if (hours != null) {
            datastore.bulkDelete(BeanDataTarget.of(TimesheetEntry.class)).filter(ENTRY_NUMBER.eq(saved.getNumber()))
                    .execute();
            int position = 0;
            for (Map.Entry<String, BigDecimal[]> row : hours.entrySet()) {
                TimesheetEntry entry = new TimesheetEntry();
                entry.setTimesheetNumber(saved.getNumber());
                entry.setPosition(position++);
                entry.setProjectKey(row.getKey());
                entry.fillWeek(row.getValue());
                entries.save(entry);
            }
        }
        return saved;
    }

    public Map<String, BigDecimal[]> hours(String number) {
        Map<String, BigDecimal[]> result = new LinkedHashMap<>();
        for (TimesheetEntry e : entries(number)) {
            result.put(e.getProjectKey(), e.week());
        }
        return result;
    }

    public List<TimesheetEntry> entries(String number) {
        return entries.findAll(ENTRY_NUMBER.eq(number), ENTRY_POSITION.asc()).toList();
    }

    public String nextNumber() {
        return "TS-2026-%04d".formatted(sheets.count() + 1001);
    }

    @Transactional
    public boolean transition(Timesheet timesheet, String from, String to, String approver) {
        Optional<Timesheet> stored = findById(timesheet.getId());
        if (stored.isEmpty() || !from.equals(stored.get().getStatus())) {
            return false;
        }
        stored.get().setStatus(to);
        if (approver != null) {
            stored.get().setApprover(approver);
        }
        stored.get().setLastActivity(Instant.now());
        sheets.save(stored.get());
        return true;
    }
}
