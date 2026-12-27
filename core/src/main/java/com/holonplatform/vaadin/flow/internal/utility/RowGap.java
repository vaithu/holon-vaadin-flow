package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum RowGap {
    XSMALL(CssClasses.CLASS_GAP_Y_XS),
    SMALL(CssClasses.CLASS_GAP_Y_S),
    MEDIUM(CssClasses.CLASS_GAP_Y_M),
    LARGE(CssClasses.CLASS_GAP_Y_L),
    XLARGE(CssClasses.CLASS_GAP_Y_XL);

    private final String className;

    RowGap(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
