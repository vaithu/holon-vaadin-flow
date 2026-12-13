package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrder;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrderLine;

/**
 * Datastore-backed access to {@link SalesOrder}: lines, status changes, the amounts behind the pipeline, and what is
 * derived when an order is saved. Paged reads, lookups and saving come from {@link EntityService}.
 */
@Service
public class SalesOrderService extends EntityService<SalesOrder> {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CUSTOMER = StringProperty.create("customerName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final PathProperty<Instant> ORDERED_AT = PathProperty.create("orderedAt", Instant.class);
    public static final StringProperty LINE_NUMBER = StringProperty.create("orderNumber");
    public static final PathProperty<Integer> LINE_POSITION = PathProperty.create("position", Integer.class);

    private static final DataTarget<?> TARGET = DataTarget.named("salesorder");
    private static final DataTarget<?> LINE_TARGET = DataTarget.named("salesorderline");

    public SalesOrderService(Datastore datastore) {
        super(datastore, SalesOrder.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return ORDERED_AT.desc();
    }

    @Override
    protected QueryFilter search(String text) {
        return CUSTOMER.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
    }

    /** Derives the total from subtotal, discount, delivery and tax, before the order is saved. */
    @Override
    protected void beforeSave(SalesOrder order) {
        BigDecimal discount = order.getDiscount() == null ? BigDecimal.ZERO : order.getDiscount();
        BigDecimal delivery = order.getDelivery() == null ? BigDecimal.ZERO : order.getDelivery();
        order.setTotal(order.getSubtotal().subtract(discount).add(delivery).add(order.tax()));
        if (order.getItemCount() == null) {
            order.setItemCount(0);
        }
        if (order.getOrderedAt() == null) {
            order.setOrderedAt(Instant.now());
        }
    }

    /** Sum of the totals of the orders in a status. */
    public BigDecimal totalOf(String status) {
        return datastore.query(TARGET).filter(STATUS.eq(status)).stream(BeanProjection.of(SalesOrder.class))
                .map(SalesOrder::getTotal).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<SalesOrderLine> lines(String orderNumber) {
        return datastore.query(LINE_TARGET).filter(LINE_NUMBER.eq(orderNumber)).sort(LINE_POSITION.asc())
                .stream(BeanProjection.of(SalesOrderLine.class)).toList();
    }

    public String nextNumber() {
        return "SO-%05d".formatted(countNow(null) + 88200);
    }

    /** Accepting an order confirms it. */
    @Transactional
    public void accept(SalesOrder order) {
        changeStatus(order, SalesOrder.STATUS_CONFIRMED);
    }

    @Transactional
    public void reject(SalesOrder order) {
        changeStatus(order, SalesOrder.STATUS_REJECTED);
    }

    private void changeStatus(SalesOrder order, String status) {
        SalesOrder managed = entityManager().find(SalesOrder.class, order.getId());
        if (managed != null) {
            managed.setStatus(status);
            discardKeptFigures();
        }
    }
}
