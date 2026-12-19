package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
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
import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrder;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrderLine;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link SalesOrder}: lazy chunked reads, counts, lines, status changes, the amounts behind the
 * pipeline and what is derived when an order is saved. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class SalesOrderService {

    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty CUSTOMER = StringProperty.create("customerName");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final PathProperty<Instant> ORDERED_AT = PathProperty.create("orderedAt", Instant.class);
    public static final StringProperty LINE_NUMBER = StringProperty.create("orderNumber");
    public static final PathProperty<Integer> LINE_POSITION = PathProperty.create("position", Integer.class);

    private static final PathProperty<Long> IDENTIFIER = PathProperty.create("id", Long.class);
    private static final String RESOURCE = "salesorder";

    private final BeanDatastoreHelper<SalesOrder> orders;
    private final BeanDatastoreHelper<SalesOrderLine> orderLines;
    private final java.util.function.Supplier<GroupedCounts> statusCounts;

    public SalesOrderService(Datastore datastore) {
        this.statusCounts = () -> GroupedCounts.load(datastore, SalesOrder.class, STATUS);
        this.orders = BeanDatastoreHelper.of(datastore, SalesOrder.class);
        this.orderLines = BeanDatastoreHelper.of(datastore, SalesOrderLine.class);
    }

    /** One chunk of rows in the order the list asks for (latest order first by default); never counts. */
    public Stream<SalesOrder> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return orders.findStableSlice(limit, offset, withSearch(text, filter), sort == null ? ORDERED_AT.desc() : sort)
                .toList().stream();
    }

    /** Rows before the order in the list's order, by one count: scrolls the detail's list to the clicked row. */
    public Integer positionOf(SalesOrder item, String text, QueryFilter filter, QuerySort sort) {
        long index = orders.positionOf(item, withSearch(text, filter), sort == null ? ORDERED_AT.desc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = CUSTOMER.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? orders.count() : orders.count(filter);
    }

    /** Count per status in one grouped query: feeds the subtitle and the KPI cards. */
    public GroupedCounts statusCounts() {
        return statusCounts.get();
    }

    public Optional<SalesOrder> findById(Long id) {
        return orders.findOne(IDENTIFIER.eq(id));
    }

    public Optional<SalesOrder> findFirst() {
        return orders.findStableSlice(1, 0, null, ORDERED_AT.desc()).findFirst();
    }

    /**
     * Derives the total from subtotal, discount, delivery and tax, then saves.
     *
     * @throws SecurityException when the caller lacks {@code salesorder:create} or {@code salesorder:update}
     */
    @Transactional
    public SalesOrder save(SalesOrder order) {
        AccessPolicy.current().require(
                AccessPolicy.key(RESOURCE, order.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        BigDecimal discount = order.getDiscount() == null ? BigDecimal.ZERO : order.getDiscount();
        BigDecimal delivery = order.getDelivery() == null ? BigDecimal.ZERO : order.getDelivery();
        order.setTotal(order.getSubtotal().subtract(discount).add(delivery).add(order.tax()));
        if (order.getItemCount() == null) {
            order.setItemCount(0);
        }
        if (order.getOrderedAt() == null) {
            order.setOrderedAt(Instant.now());
        }
        SalesOrder saved = orders.save(order).getResult().orElse(order);
        return saved;
    }

    /** Sum of the totals of the orders in a status. */
    public BigDecimal totalOf(String status) {
        return orders.findAll(STATUS.eq(status)).map(SalesOrder::getTotal).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<SalesOrderLine> lines(String orderNumber) {
        return orderLines.findAll(LINE_NUMBER.eq(orderNumber), LINE_POSITION.asc()).toList();
    }

    public String nextNumber() {
        return "SO-%05d".formatted(orders.count() + 88200);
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
        findById(order.getId()).ifPresent(stored -> {
            stored.setStatus(status);
            orders.save(stored);
        });
    }
}
