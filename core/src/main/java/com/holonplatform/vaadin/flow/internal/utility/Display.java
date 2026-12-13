package com.holonplatform.vaadin.flow.internal.utility;

public enum Display {
    FLEX("flex"),
    GRID("grid");

    private final String className;

    Display(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
