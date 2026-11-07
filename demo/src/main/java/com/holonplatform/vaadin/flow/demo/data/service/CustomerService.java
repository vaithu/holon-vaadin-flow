package com.holonplatform.vaadin.flow.demo.data.service;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Datastore-backed access to {@link Customer}: paged reads for the list, point lookups for the
 * detail, the counts behind the chips and KPI cards, and saving new customers.
 */
@Service
public class CustomerService {

    public static final StringProperty NAME = StringProperty.create("name");
    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty TIER = StringProperty.create("tier");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final PathProperty<Long> ID = PathProperty.create("id", Long.class);
    public static final PathProperty<Integer> OVERDUE_DAYS = PathProperty.create("overdueDays", Integer.class);

    private static final DataTarget<?> TARGET = DataTarget.named("crmcustomer");

    private final Datastore datastore;

    @PersistenceContext
    private EntityManager entityManager;

    public CustomerService(Datastore datastore) {
        this.datastore = datastore;
    }

    @Transactional(readOnly = true)
    public Stream<Customer> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        var query = datastore.query(TARGET).restrict(limit, offset).sort(sort != null ? sort : NAME.asc());
        QueryFilter combined = combine(text, filter);
        if (combined != null) {
            query = query.filter(combined);
        }
        return query.stream(BeanProjection.of(Customer.class)).toList().stream();
    }

    @Transactional(readOnly = true)
    public long count(QueryFilter filter) {
        var query = datastore.query(TARGET);
        if (filter != null) {
            query = query.filter(filter);
        }
        return query.count();
    }

    @Transactional(readOnly = true)
    public BigDecimal totalOpenAr() {
        return datastore.query(TARGET).stream(BeanProjection.of(Customer.class))
                .map(Customer::getOpenAr).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findById(Long id) {
        return datastore.query(TARGET).filter(ID.eq(id)).restrict(1, 0).stream(BeanProjection.of(Customer.class))
                .findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findFirst() {
        return datastore.query(TARGET).sort(NAME.asc()).restrict(1, 0)
                .stream(BeanProjection.of(Customer.class)).findFirst();
    }

    @Transactional(readOnly = true)
    public boolean existsByName(String name) {
        return count(NAME.eq(name)) > 0;
    }

    @Transactional(readOnly = true)
    public String nextNumber() {
        return "C-2026-%04d".formatted(count(null) + 1000);
    }

    @Transactional
    public Customer save(Customer customer) {
        if (customer.getLastActivity() == null) {
            customer.setLastActivity(Instant.now());
        }
        if (customer.getOpenAr() == null) {
            customer.setOpenAr(BigDecimal.ZERO);
        }
        return entityManager.merge(customer);
    }

    private static QueryFilter combine(String text, QueryFilter filter) {
        QueryFilter search = null;
        if (text != null && !text.isBlank()) {
            search = NAME.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
        }
        if (search == null) {
            return filter;
        }
        return filter == null ? search : search.and(filter);
    }
}
