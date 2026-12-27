package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum FlexDirection {
    COLUMN(CssClasses.CLASS_FLEX_COL),
    COLUMN_REVERSE(CssClasses.CLASS_FLEX_COL_REVERSE),
    ROW(CssClasses.CLASS_FLEX_ROW),
    ROW_REVERSE(CssClasses.CLASS_FLEX_ROW_REVERSE);

    private final String className;

    FlexDirection(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
