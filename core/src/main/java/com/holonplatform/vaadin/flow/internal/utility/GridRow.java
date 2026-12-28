package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum GridRow {
    ROWS_1(CssClasses.CLASS_GRID_ROWS_1),
    ROWS_2(CssClasses.CLASS_GRID_ROWS_2),
    ROWS_3(CssClasses.CLASS_GRID_ROWS_3),
    ROWS_4(CssClasses.CLASS_GRID_ROWS_4),
    ROWS_5(CssClasses.CLASS_GRID_ROWS_5),
    ROWS_6(CssClasses.CLASS_GRID_ROWS_6);

    private final String value;

    GridRow(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}