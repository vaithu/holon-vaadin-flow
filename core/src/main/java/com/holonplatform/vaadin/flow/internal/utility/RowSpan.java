package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum RowSpan {
    ROW_SPAN_1(CssClasses.CLASS_ROW_SPAN_1),
    ROW_SPAN_2(CssClasses.CLASS_ROW_SPAN_2),
    ROW_SPAN_3(CssClasses.CLASS_ROW_SPAN_3),
    ROW_SPAN_4(CssClasses.CLASS_ROW_SPAN_4),
    ROW_SPAN_5(CssClasses.CLASS_ROW_SPAN_5),
    ROW_SPAN_6(CssClasses.CLASS_ROW_SPAN_6);

    private final String value;

    RowSpan(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}