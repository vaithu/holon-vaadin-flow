package com.holonplatform.vaadin.flow.demo.data.service;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.StockAlert;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing;
import org.springframework.stereotype.Service;

import java.util.stream.Stream;

/**
 * Datastore-backed stock alert reads for the ListingBundle example.
 */
@Service
public class StockAlertService extends EntityService<StockAlert> {

    private static final StringProperty SKU = StringProperty.create("sku");
    private static final StringProperty NAME = StringProperty.create("name");
    private static final StringProperty WAREHOUSE = StringProperty.create("warehouse");
    private static final StringProperty BAY = StringProperty.create("bay");
    private static final PathProperty<Integer> DISPLAY_ORDER = PathProperty.create("displayOrder", Integer.class);

    public StockAlertService(Datastore datastore) {
        super(datastore, StockAlert.class, DataTarget.named("crmstockalert"));
    }

    @Override
    protected QuerySort defaultSort() {
        return DISPLAY_ORDER.asc();
    }

    @Override
    protected QueryFilter search(String text) {
        return SKU.containsIgnoreCase(text)
                .or(NAME.containsIgnoreCase(text))
                .or(WAREHOUSE.containsIgnoreCase(text))
                .or(BAY.containsIgnoreCase(text));
    }

    public Stream<ThresholdAlertListing.Row> fetchRows(int offset, int limit, String text) {
        return fetch(offset, limit, text, null, null).map(StockAlert::toAlertRow);
    }
}
