package com.holonplatform.vaadin.flow.demo.data.io;

import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.StringProperty;

import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * The bulk import/export contract for
 * {@link com.holonplatform.vaadin.flow.demo.data.entity.CustomerOrder}.
 *
 * <p>
 * A second schema exists in the demo mainly to show what the template catalogue is for: as soon as
 * an application can import more than one kind of record, a user needs somewhere to find out which
 * spreadsheet belongs to which import, and what each one expects.
 * </p>
 */
public final class CustomerOrderImportSchema {

    public static final DataTarget<?> TARGET = DataTarget.named("customerorder");

    public static final NumericProperty<Long> CUSTOMER_ID = NumericProperty.longType("customerId");
    public static final StringProperty ORDER_NUMBER = StringProperty.create("orderNumber");
    public static final StringProperty ORDER_DATE = StringProperty.create("orderDate");
    public static final StringProperty STATUS = StringProperty.create("status");
    public static final StringProperty AMOUNT = StringProperty.create("amount");

    private static final ImportSchema SCHEMA = ImportSchema.builder("Sales order", TARGET)
            .column(ImportColumn.of(ORDER_NUMBER, "Order number")
                    .required()
                    .example("SO-2024-0117")
                    .notes("Your own reference for the order. Must be unique."))
            .column(ImportColumn.of(CUSTOMER_ID, "Customer id")
                    .required()
                    .example("1042")
                    .notes("The numeric id of an existing customer. Orders for unknown customers "
                            + "are rejected, so check the Customers view first."))
            .column(ImportColumn.of(ORDER_DATE, "Order date")
                    .required()
                    .example("2024-03-17")
                    .notes("The date the order was placed, as YYYY-MM-DD."))
            .column(ImportColumn.of(STATUS, "Status")
                    .example("Open")
                    .notes("One of Open, Shipped or Cancelled. Leave blank for Open."))
            .column(ImportColumn.of(AMOUNT, "Amount")
                    .example("1249.50")
                    .notes("Total order value excluding tax, with '.' as the decimal separator."))
            .note("One order per row. Order lines are imported separately.")
            .build();

    private CustomerOrderImportSchema() {
    }

    /**
     * Get the shared schema instance.
     *
     * @return the sales order import/export schema
     */
    public static ImportSchema get() {
        return SCHEMA;
    }

}
