package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum Position {
    ABSOLUTE(CssClasses.CLASS_ABSOLUTE),
    FIXED(CssClasses.CLASS_FIXED),
    RELATIVE(CssClasses.CLASS_RELATIVE),
    STATIC(CssClasses.CLASS_STATIC),
    STICKY(CssClasses.CLASS_STICKY);

    private final String className;

    Position(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
