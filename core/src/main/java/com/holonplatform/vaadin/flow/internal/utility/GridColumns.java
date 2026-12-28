package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum GridColumns {
    COLUMNS_1(CssClasses.CLASS_GRID_COLS_1),
    COLUMNS_2(CssClasses.CLASS_GRID_COLS_2),
    COLUMNS_3(CssClasses.CLASS_GRID_COLS_3),
    COLUMNS_4(CssClasses.CLASS_GRID_COLS_4),
    COLUMNS_5(CssClasses.CLASS_GRID_COLS_5),
    COLUMNS_6(CssClasses.CLASS_GRID_COLS_6),
    COLUMNS_7(CssClasses.CLASS_GRID_COLS_7),
    COLUMNS_8(CssClasses.CLASS_GRID_COLS_8),
    COLUMNS_9(CssClasses.CLASS_GRID_COLS_9),
    COLUMNS_10(CssClasses.CLASS_GRID_COLS_10),
    COLUMNS_11(CssClasses.CLASS_GRID_COLS_11),
    COLUMNS_12(CssClasses.CLASS_GRID_COLS_12);

    private final String className;

    GridColumns(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
