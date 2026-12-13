package com.holonplatform.vaadin.flow.internal.utility;

public enum ColumnGap {
    XSMALL("gap-x-xs"),
    SMALL("gap-x-s"),
    MEDIUM("gap-x-m"),
    LARGE("gap-x-l"),
    XLARGE("gap-x-xl");

    private final String className;

    ColumnGap(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
