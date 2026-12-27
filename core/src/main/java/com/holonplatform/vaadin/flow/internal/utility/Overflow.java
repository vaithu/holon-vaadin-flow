package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum Overflow {
    AUTO(CssClasses.CLASS_OVERFLOW_AUTO),
    HIDDEN(CssClasses.CLASS_OVERFLOW_HIDDEN);

    private final String className;

    Overflow(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
