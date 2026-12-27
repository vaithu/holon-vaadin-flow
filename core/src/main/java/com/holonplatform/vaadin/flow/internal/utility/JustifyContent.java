package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum JustifyContent {
    AROUND(CssClasses.CLASS_JUSTIFY_AROUND),
    BETWEEN(CssClasses.CLASS_JUSTIFY_BETWEEN),
    CENTER(CssClasses.CLASS_JUSTIFY_CENTER),
    END(CssClasses.CLASS_JUSTIFY_END),
    EVENLY(CssClasses.CLASS_JUSTIFY_EVENLY),
    START(CssClasses.CLASS_JUSTIFY_START);

    private final String className;

    JustifyContent(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
