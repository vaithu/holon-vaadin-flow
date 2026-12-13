package com.holonplatform.vaadin.flow.internal.utility;

public enum AlignItems {
    BASELINE("items-baseline"),
    CENTER("items-center"),
    END("items-end"),
    START("items-start"),
    STRETCH("items-stretch");

    private final String className;

    AlignItems(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
