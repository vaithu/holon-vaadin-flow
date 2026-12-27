package com.holonplatform.vaadin.flow.internal;

import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.customfield.CustomField;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Span;

public class DateRangeField extends CustomField<DateRange> {

    private DatePicker startDatePicker;
    private DatePicker endDatePicker;

    public DateRangeField(String label) {
        this();
        setLabel(label);
    }

    public DateRangeField() {
        startDatePicker = new DatePicker();
        String startDateLabel = LocalizationProvider.localize("Start date", "date_range.start_placeholder");
        startDatePicker.setPlaceholder(startDateLabel);
        startDatePicker.setAriaLabel(startDateLabel);

        endDatePicker = new DatePicker();
        String endDateLabel = LocalizationProvider.localize("End date", "date_range.end_placeholder");
        endDatePicker.setPlaceholder(endDateLabel);
        endDatePicker.setAriaLabel(endDateLabel);

        add(startDatePicker, new Span(" – "), endDatePicker);
    }
    @Override
    protected DateRange generateModelValue() {
        return new DateRange(startDatePicker.getValue(), endDatePicker.getValue());
    }

    @Override
    protected void setPresentationValue(DateRange dateRange) {
        startDatePicker.setValue(dateRange.start());
        endDatePicker.setValue(dateRange.end());
    }
}
