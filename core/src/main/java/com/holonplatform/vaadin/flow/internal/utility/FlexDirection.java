package com.holonplatform.vaadin.flow.internal.utility;

public enum FlexDirection {
    COLUMN("flex-col"),
    COLUMN_REVERSE("flex-col-reverse"),
    ROW("flex-row"),
    ROW_REVERSE("flex-row-reverse");

    private final String className;

    FlexDirection(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
