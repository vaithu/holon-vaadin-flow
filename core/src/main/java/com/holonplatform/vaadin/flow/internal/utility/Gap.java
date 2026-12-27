package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum Gap {
    XSMALL(CssClasses.CLASS_GAP_XS),
    SMALL(CssClasses.CLASS_GAP_S),
    MEDIUM(CssClasses.CLASS_GAP_M),
    LARGE(CssClasses.CLASS_GAP_L),
    XLARGE(CssClasses.CLASS_GAP_XL);

    private final String className;

    Gap(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }

    public ColumnGap getColumnGap() {
        return ColumnGap.valueOf(this.name());
    }

    public RowGap getRowGap() {
        return RowGap.valueOf(this.name());
    }
}
