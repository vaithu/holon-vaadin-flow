package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum ColumnSpan {
    COLUMN_SPAN_1(CssClasses.CLASS_COL_SPAN_1),
    COLUMN_SPAN_2(CssClasses.CLASS_COL_SPAN_2),
    COLUMN_SPAN_3(CssClasses.CLASS_COL_SPAN_3),
    COLUMN_SPAN_4(CssClasses.CLASS_COL_SPAN_4),
    COLUMN_SPAN_5(CssClasses.CLASS_COL_SPAN_5),
    COLUMN_SPAN_6(CssClasses.CLASS_COL_SPAN_6),
    COLUMN_SPAN_7(CssClasses.CLASS_COL_SPAN_7),
    COLUMN_SPAN_8(CssClasses.CLASS_COL_SPAN_8),
    COLUMN_SPAN_9(CssClasses.CLASS_COL_SPAN_9),
    COLUMN_SPAN_10(CssClasses.CLASS_COL_SPAN_10),
    COLUMN_SPAN_11(CssClasses.CLASS_COL_SPAN_11),
    COLUMN_SPAN_12(CssClasses.CLASS_COL_SPAN_12);

    private final String className;

    ColumnSpan(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
