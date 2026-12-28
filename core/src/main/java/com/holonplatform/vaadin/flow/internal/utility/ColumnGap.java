package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum ColumnGap {
    XSMALL(CssClasses.CLASS_GAP_X_XS),
    SMALL(CssClasses.CLASS_GAP_X_S),
    MEDIUM(CssClasses.CLASS_GAP_X_M),
    LARGE(CssClasses.CLASS_GAP_X_L),
    XLARGE(CssClasses.CLASS_GAP_X_XL);

    private final String className;

    ColumnGap(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
