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
import com.holonplatform.vaadin.flow.demo.data.entity.Vehicle;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Vehicle}: lazy chunked reads, counts and saving. Standalone Spring service over
 * {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class VehicleService {

    public static final StringProperty PLATE = StringProperty.create("plate");
    public static final StringProperty MAKE = StringProperty.create("make");
    public static final StringProperty MODEL = StringProperty.create("model");
    public static final StringProperty FUEL = StringProperty.create("fuelType");

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "vehicles";

    private final BeanDatastoreHelper<Vehicle> vehicles;
    private final java.util.function.Supplier<GroupedCounts> fuelCounts;

    public VehicleService(Datastore datastore) {
        this.fuelCounts = () -> GroupedCounts.load(datastore, Vehicle.class, FUEL);
        this.vehicles = BeanDatastoreHelper.of(datastore, Vehicle.class);
    }

    /** One chunk of rows in the order the list asks for (by plate by default); never counts. */
    public Stream<Vehicle> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return vehicles.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? PLATE.asc() : sort)
                .toList().stream();
    }

    /** Rows before the vehicle in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(Vehicle item, String text, QueryFilter filter, QuerySort sort) {
        long index = vehicles.positionOf(item, withSearch(text, filter), sort == null ? PLATE.asc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = PLATE.containsIgnoreCase(text).or(MAKE.containsIgnoreCase(text))
                .or(MODEL.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? vehicles.count() : vehicles.count(filter);
    }

    /** Count per fuel type in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts fuelCounts() {
        return fuelCounts.get();
    }

    public Optional<Vehicle> findById(Long id) {
        return vehicles.findOne(IDENTIFIER.eq(id));
    }

    public Optional<Vehicle> findFirst() {
        return vehicles.findStableSlice(1, 0, null, PLATE.asc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code vehicles:create} or {@code vehicles:update} */
    @Transactional
    public Vehicle save(Vehicle vehicle) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, vehicle.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        Vehicle saved = vehicles.save(vehicle).getResult().orElse(vehicle);
        return saved;
    }
}
