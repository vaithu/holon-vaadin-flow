package com.holonplatform.vaadin.flow.demo.data.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.holonplatform.core.beans.BeanDataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.entity.CustomerModel;
import com.iyensoft.vaadin.flow.components.AccessPolicy;

/**
 * Database access for {@link Customer}: lazy chunked reads, the counts behind the chips and KPI cards, the totals, and
 * what is derived when a customer is saved. Standalone Spring service over {@link BeanDatastoreHelper}.
 */
@Service
@Transactional(readOnly = true)
public class CustomerService {

    private static final String RESOURCE = "customer";

    private final Datastore datastore;
    private final BeanDatastoreHelper<Customer> customers;

    public CustomerService(Datastore datastore) {
        this.datastore = datastore;
        this.customers = BeanDatastoreHelper.of(datastore, Customer.class);
    }

    /** One chunk of rows in the order the list asks for (by name by default); never counts. */
    public Stream<Customer> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return customers.findStableSlice(limit, offset, withSearch(text, filter),
                sort == null ? CustomerModel.NAME.asc() : sort)
                .toList().stream();
    }

    /**
     * Rows before the customer in the list's order, by one count: scrolls the detail's list to the clicked row.
     * Cosmetic, so it is cut off after two seconds rather than hold a connection on a slow table.
     */
    @Transactional(readOnly = true, timeout = 2)
    public Integer positionOf(Customer item, String text, QueryFilter filter, QuerySort sort) {
        long index = customers.positionOf(item, withSearch(text, filter),
                sort == null ? CustomerModel.NAME.asc() : sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }

    private static QueryFilter withSearch(String text, QueryFilter filter) {
        if (text == null || text.isBlank()) {
            return filter;
        }
        QueryFilter match = CustomerModel.NAME.containsIgnoreCase(text)
                .or(CustomerModel.NUMBER.containsIgnoreCase(text));
        return filter == null ? match : match.and(filter);
    }

    /** Row count of a filter ({@code null} = all). */
    public long count(QueryFilter filter) {
        return filter == null ? customers.count() : customers.count(filter);
    }

    /** Count per status in one live grouped query: read the total and churn-risk figures from one snapshot. */
    public GroupedCounts statusCounts() {
        return GroupedCounts.load(datastore, Customer.class, CustomerModel.STATUS);
    }

    public Optional<Customer> findById(Long id) {
        return customers.findOne(CustomerModel.ID.eq(id));
    }

    public Optional<Customer> findFirst() {
        return customers.findStableSlice(1, 0, null, CustomerModel.NAME.asc()).findFirst();
    }

    /** @throws SecurityException when the caller lacks {@code customer:create} or {@code customer:update} */
    @Transactional
    public Customer save(Customer customer) {
        AccessPolicy.current().require(AccessPolicy.key(RESOURCE,
                customer.getId() == null ? AccessPolicy.CREATE : AccessPolicy.UPDATE));
        if (customer.getCreatedAt() == null) {
            customer.setCreatedAt(Instant.now());
        }
        if (customer.getLastActivity() == null) {
            customer.setLastActivity(Instant.now());
        }
        if (customer.getOpenAr() == null) {
            customer.setOpenAr(BigDecimal.ZERO);
        }
        Customer saved = customers.save(customer).getResult().orElse(customer);
        return saved;
    }

    public BigDecimal totalOpenAr() {
        return sum(CustomerModel.OPEN_AR);
    }

    public BigDecimal totalArr() {
        return sum(CustomerModel.ARR);
    }

    private BigDecimal sum(NumericProperty<BigDecimal> column) {
        return datastore.query(BeanDataTarget.of(Customer.class)).findOne(column.sum()).orElse(BigDecimal.ZERO);
    }

    public boolean existsByName(String name) {
        return customers.count(CustomerModel.NAME.eq(name)) > 0;
    }

    public Optional<Customer> findByNumber(String number) {
        return customers.findFirst(CustomerModel.NUMBER.eq(number));
    }

    public String nextNumber() {
        return "C-2026-%04d".formatted(customers.count() + 1000);
    }
}
