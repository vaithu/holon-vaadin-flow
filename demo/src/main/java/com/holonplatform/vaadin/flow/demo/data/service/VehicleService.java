package com.holonplatform.vaadin.flow.demo.data.service;

import org.springframework.stereotype.Service;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Vehicle;

/** Datastore-backed access to {@link Vehicle}. */
@Service
public class VehicleService extends EntityService<Vehicle> {

    public static final StringProperty PLATE = StringProperty.create("plate");
    public static final StringProperty MAKE = StringProperty.create("make");
    public static final StringProperty MODEL = StringProperty.create("model");
    public static final StringProperty FUEL = StringProperty.create("fuelType");

    private static final DataTarget<?> TARGET = DataTarget.named("crmvehicle");

    public VehicleService(Datastore datastore) {
        super(datastore, Vehicle.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return PLATE.asc();
    }

    @Override
    protected QueryFilter search(String text) {
        return PLATE.containsIgnoreCase(text).or(MAKE.containsIgnoreCase(text)).or(MODEL.containsIgnoreCase(text));
    }

    @Override
    protected String resource() {
        return "vehicles";
    }
}
