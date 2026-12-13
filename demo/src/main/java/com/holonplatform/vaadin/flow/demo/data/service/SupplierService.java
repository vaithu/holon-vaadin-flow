package com.holonplatform.vaadin.flow.demo.data.service;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;

/**
 * Datastore-backed access to {@link Supplier}: the counts behind the chips and the cards, and the number given to a
 * new supplier. Paged reads, lookups and saving come from {@link EntityService}.
 */
@Service
public class SupplierService extends EntityService<Supplier> {

    public static final StringProperty NAME = StringProperty.create("name");
    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CATEGORY = StringProperty.create("category");
    public static final StringProperty STATUS = StringProperty.create("status");

    public SupplierService(Datastore datastore) {
        super(datastore, Supplier.class, DataTarget.named("supplier"));
    }

    @Override
    protected QuerySort defaultSort() {
        return NAME.asc();
    }

    @Override
    protected QueryFilter search(String text) {
        return NAME.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text))
                .or(CATEGORY.containsIgnoreCase(text));
    }

    @Override
    protected void beforeSave(Supplier supplier) {
        supplier.setLastActivity(Instant.now());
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
        Supplier stored = entityManager().find(Supplier.class, supplier.getId());
        if (stored != null) {
            stored.setStatus(status);
            stored.setLastActivity(Instant.now());
            discardKeptFigures();
        }
    }

    public boolean existsByName(String name) {
        return count(NAME.eq(name)) > 0;
    }

    public String nextNumber() {
        return "S-%04d".formatted(countNow(null) + 1);
    }
}
