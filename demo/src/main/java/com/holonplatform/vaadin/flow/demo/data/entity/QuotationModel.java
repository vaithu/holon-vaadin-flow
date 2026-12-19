package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.holonplatform.core.beans.BeanDataTarget;
import com.holonplatform.core.datastore.DataTarget;
import com.holonplatform.core.property.NumericProperty;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.StringProperty;

/**
 * The Holon properties of {@link Quotation} and {@link QuotationLine}, named after the bean paths. Screens and
 * services build filters and sorts from these, never from literals.
 */
public interface QuotationModel {

    BeanDataTarget<Quotation> TARGET = BeanDataTarget.of(Quotation.class);

    BeanDataTarget<QuotationLine> LINE_TARGET = BeanDataTarget.of(QuotationLine.class);

    NumericProperty<Long> ID = TARGET.property(NumericProperty.longType("id"));
    NumericProperty<BigDecimal> TOTAL = TARGET.property(NumericProperty.bigDecimalType("total"));
    StringProperty NUMBER = TARGET.property(StringProperty.create("number"));
    StringProperty CUSTOMER = TARGET.property(StringProperty.create("customerName"));
    StringProperty STATUS = TARGET.property(StringProperty.create("status"));
    PathProperty<LocalDate> ISSUE_DATE = TARGET.property(PathProperty.create("issueDate", LocalDate.class));
    PathProperty<LocalDate> VALID_UNTIL = TARGET.property(PathProperty.create("validUntil", LocalDate.class));
    StringProperty OWNER = TARGET.property(StringProperty.create("owner"));

    StringProperty LINE_NUMBER = LINE_TARGET.property(StringProperty.create("quotationNumber"));
    NumericProperty<Integer> LINE_POSITION = LINE_TARGET.property(NumericProperty.integerType("position"));
}
