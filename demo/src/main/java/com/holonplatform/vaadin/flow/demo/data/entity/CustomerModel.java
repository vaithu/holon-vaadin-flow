package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.holonplatform.core.beans.BeanDataTarget;
import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;

/**
 * The Holon properties of {@link Customer}, named after the bean paths. Screens and services build filters and sorts
 * from these, never from literals.
 */
public interface CustomerModel {

    BeanDataTarget<Customer> TARGET = BeanDataTarget.of(Customer.class);

    NumericProperty<Long> ID = TARGET.property(NumericProperty.longType("id"));
    StringProperty NAME = TARGET.property(StringProperty.create("name"));
    StringProperty NUMBER = TARGET.property(StringProperty.create("number"));
    StringProperty TIER = TARGET.property(StringProperty.create("tier"));
    StringProperty STATUS = TARGET.property(StringProperty.create("status"));
    PathProperty<Integer> OVERDUE_DAYS = TARGET.property(PathProperty.create("overdueDays", Integer.class));
    PathProperty<Instant> LAST_ACTIVITY = TARGET.property(PathProperty.create("lastActivity", Instant.class));
    PathProperty<Instant> CREATED_AT = TARGET.property(PathProperty.create("createdAt", Instant.class));
    NumericProperty<BigDecimal> OPEN_AR = TARGET.property(NumericProperty.bigDecimalType("openAr"));
    NumericProperty<BigDecimal> ARR = TARGET.property(NumericProperty.bigDecimalType("arr"));
    StringProperty REGION = TARGET.property(StringProperty.create("region"));
    StringProperty OWNER = TARGET.property(StringProperty.create("owner"));
    NumericProperty<Integer> OPEN_ORDERS = TARGET.property(NumericProperty.integerType("openOrders"));

    List<PathProperty<?>> LIST_COLUMNS = List.of(NAME, REGION, TIER, OWNER, OPEN_AR, OPEN_ORDERS, ARR, STATUS,
            LAST_ACTIVITY);
}
