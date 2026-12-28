package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum FlexWrap {
    NOWRAP(CssClasses.CLASS_FLEX_NOWRAP),
    WRAP(CssClasses.CLASS_FLEX_WRAP),
    WRAP_REVERSE(CssClasses.CLASS_FLEX_WRAP_REVERSE);

    private final String className;

    FlexWrap(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
