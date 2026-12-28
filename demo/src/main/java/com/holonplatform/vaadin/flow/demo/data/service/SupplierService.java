package com.holonplatform.vaadin.flow.demo.data.service;

import java.time.Instant;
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
import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Supplier}: lazy chunked reads, the counts behind the chips and the cards, status changes
 * and the number given to a new supplier. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class SupplierService {

    public static final StringProperty NAME = StringProperty.create("name");
    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CATEGORY = StringProperty.create("category");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "supplier";

    private final BeanDatastoreHelper<Supplier> suppliers;
    private final java.util.function.Supplier<GroupedCounts> statusCounts;

    public SupplierService(Datastore datastore) {
        this.statusCounts = () -> GroupedCounts.load(datastore, Supplier.class, STATUS);
        this.suppliers = BeanDatastoreHelper.of(datastore, Supplier.class);
    }

    /** One chunk of rows in the order the list asks for (by name by default); never counts. */
    public Stream<Supplier> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return suppliers.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NAME.asc() : sort)
                .toList().stream();
    }

    /** Rows before the supplier in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(Supplier item, String text, QueryFilter filter, QuerySort sort) {
        long index = suppliers.positionOf(item, withSearch(text, filter), sort == null ? NAME.asc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = NAME.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text))
                .or(CATEGORY.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? suppliers.count() : suppliers.count(filter);
    }

    /** Count per status in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts statusCounts() {
        return statusCounts.get();
    }

    public Optional<Supplier> findById(Long id) {
        return suppliers.findOne(IDENTIFIER.eq(id));
    }

    public Optional<Supplier> findFirst() {
        return suppliers.findStableSlice(1, 0, null, NAME.asc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code supplier:create} or {@code supplier:update} */
    @Transactional
    public Supplier save(Supplier supplier) {
        AccessPolicy.current().require(AccessPolicy.key(RESOURCE,
                supplier.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        supplier.setLastActivity(Instant.now());
        Supplier saved = suppliers.save(supplier).getResult().orElse(supplier);
        return saved;
    }

    /** Pauses a supplier: it stays on record but should not get new orders. */
    @Transactional
    public void putOnHold(Supplier supplier) {
        changeStatus(supplier, Supplier.STATUS_ON_HOLD);
    }

    /** Makes a paused or blocked supplier active again. */
    @Transactional
    public void reactivate(Supplier supplier) {
        changeStatus(supplier, Supplier.STATUS_ACTIVE);
    }

    /** Stops all business with a supplier. */
    @Transactional
    public void block(Supplier supplier) {
        changeStatus(supplier, Supplier.STATUS_BLOCKED);
    }

    private void changeStatus(Supplier supplier, String status) {
        findById(supplier.getId()).ifPresent(stored -> {
            stored.setStatus(status);
            stored.setLastActivity(Instant.now());
            suppliers.save(stored);
        });
    }

    public boolean existsByName(String name) {
        return suppliers.count(NAME.eq(name)) > 0;
    }

    public String nextNumber() {
        return "S-%04d".formatted(suppliers.count() + 1);
    }
}
