package com.holonplatform.vaadin.flow.demo.data.service;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.StringProperty;
import com.holonplatform.core.query.BeanProjection;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Datastore-backed access to {@link Customer}: the counts behind the chips and KPI cards, the totals, and what is
 * derived when a customer is saved. Paged reads, lookups and saving come from {@link EntityService}.
 */
@Service
public class CustomerService extends EntityService<Customer> {

    public static final StringProperty NAME = StringProperty.create("name");
    public static final StringProperty NUMBER = StringProperty.create("number");
    public static final StringProperty TIER = StringProperty.create("tier");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final PathProperty<Integer> OVERDUE_DAYS = PathProperty.create("overdueDays", Integer.class);
    public static final PathProperty<Instant> LAST_ACTIVITY = PathProperty.create("lastActivity", Instant.class);
    public static final NumericProperty<BigDecimal> OPEN_AR = NumericProperty.bigDecimalType("openAr");
    private static final NumericProperty<BigDecimal> ARR = NumericProperty.bigDecimalType("arr");

    private static final DataTarget<?> TARGET = DataTarget.named("crmcustomer");

    public CustomerService(Datastore datastore) {
        super(datastore, Customer.class, TARGET);
    }

    @Override
    protected QuerySort defaultSort() {
        return NAME.asc();
    }

    @Override
    protected QueryFilter search(String text) {
        return NAME.containsIgnoreCase(text).or(NUMBER.containsIgnoreCase(text));
    }

    @Override
    protected void beforeSave(Customer customer) {
        if (customer.getLastActivity() == null) {
            customer.setLastActivity(Instant.now());
        }
        if (customer.getOpenAr() == null) {
            customer.setOpenAr(BigDecimal.ZERO);
        }
    }

    public BigDecimal totalOpenAr() {
        return cached("sum:openAr", () -> sum(OPEN_AR));
    }

    public BigDecimal totalArr() {
        return cached("sum:arr", () -> sum(ARR));
    }

    private BigDecimal sum(NumericProperty<BigDecimal> column) {
        return datastore.query(TARGET).findOne(column.sum()).orElse(BigDecimal.ZERO);
    }

    public boolean existsByName(String name) {
        return count(NAME.eq(name)) > 0;
    }

    public Optional<Customer> findByNumber(String number) {
        return datastore.query(TARGET).filter(NUMBER.eq(number)).restrict(1, 0)
                .stream(BeanProjection.of(Customer.class)).findFirst();
    }

    public String nextNumber() {
        return "C-2026-%04d".formatted(countNow(null) + 1000);
    }
}
