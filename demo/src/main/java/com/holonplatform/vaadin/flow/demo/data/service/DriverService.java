package com.holonplatform.vaadin.flow.demo.data.service;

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
import com.holonplatform.vaadin.flow.demo.data.entity.Driver;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Driver}: lazy chunked reads, counts and saving. Standalone Spring service over
 * {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class DriverService {

    public static final StringProperty NAME = StringProperty.create("name");
    public static final StringProperty LICENCE = StringProperty.create("licenceNumber");
    public static final StringProperty STATUS = StringProperty.create("status");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "drivers";

    private final BeanDatastoreHelper<Driver> drivers;
    private final java.util.function.Supplier<GroupedCounts> statusCounts;

    public DriverService(Datastore datastore) {
        this.statusCounts = () -> GroupedCounts.load(datastore, Driver.class, STATUS);
        this.drivers = BeanDatastoreHelper.of(datastore, Driver.class);
    }

    /** One chunk of rows in the order the list asks for (by name by default); never counts. */
    public Stream<Driver> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return drivers.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? NAME.asc() : sort)
                .toList().stream();
    }

    /** Rows before the driver in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(Driver item, String text, QueryFilter filter, QuerySort sort) {
        long index = drivers.positionOf(item, withSearch(text, filter), sort == null ? NAME.asc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = NAME.containsIgnoreCase(text).or(LICENCE.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? drivers.count() : drivers.count(filter);
    }

    /** Count per status in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts statusCounts() {
        return statusCounts.get();
    }

    public Optional<Driver> findById(Long id) {
        return drivers.findOne(IDENTIFIER.eq(id));
    }

    public Optional<Driver> findFirst() {
        return drivers.findStableSlice(1, 0, null, NAME.asc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code drivers:create} or {@code drivers:update} */
    @Transactional
    public Driver save(Driver driver) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, driver.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        Driver saved = drivers.save(driver).getResult().orElse(driver);
        return saved;
    }
}
