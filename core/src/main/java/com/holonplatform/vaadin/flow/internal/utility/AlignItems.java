package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum AlignItems {
    BASELINE(CssClasses.CLASS_ITEMS_BASELINE),
    CENTER(CssClasses.CLASS_ITEMS_CENTER),
    END(CssClasses.CLASS_ITEMS_END),
    START(CssClasses.CLASS_ITEMS_START),
    STRETCH(CssClasses.CLASS_ITEMS_STRETCH);

    private final String className;

    AlignItems(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
