package com.holonplatform.vaadin.flow.demo.data.service;

import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.StockAlert;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing;

/**
 * Database access for {@link StockAlert}: lazy chunked reads and counts. Standalone Spring service over
 * {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class StockAlertService {

    private static final StringProperty SKU = StringProperty.create("sku");
    private static final StringProperty NAME = StringProperty.create("name");
    private static final StringProperty WAREHOUSE = StringProperty.create("warehouse");
    private static final StringProperty BAY = StringProperty.create("bay");
    private static final PathProperty<Integer> DISPLAY_ORDER = PathProperty.create("displayOrder", Integer.class);

    private final BeanDatastoreHelper<StockAlert> alerts;

    public StockAlertService(Datastore datastore) {
        this.alerts = BeanDatastoreHelper.of(datastore, StockAlert.class);
    }

    /** One chunk of rows in the order the list asks for (display order by default); never counts. */
    public Stream<StockAlert> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        QueryFilter combined = filter;
        if (text != null && !text.isBlank()) {
            QueryFilter match = SKU.containsIgnoreCase(text).or(NAME.containsIgnoreCase(text))
                    .or(WAREHOUSE.containsIgnoreCase(text)).or(BAY.containsIgnoreCase(text));
            combined = combined == null ? match : match.and(combined);
        }
        return alerts.findStableSlice(limit, offset, combined, sort == null ? DISPLAY_ORDER.asc() : sort).toList()
                .stream();
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? alerts.count() : alerts.count(filter);
    }

    public Stream<ThresholdAlertListing.Row> fetchRows(int offset, int limit, String text) {
        return fetch(offset, limit, text, null, null).map(StockAlert::toAlertRow);
    }
}
