package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum Display {
    FLEX(CssClasses.CLASS_FLEX),
    GRID(CssClasses.CLASS_GRID);

    private final String className;

    Display(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
