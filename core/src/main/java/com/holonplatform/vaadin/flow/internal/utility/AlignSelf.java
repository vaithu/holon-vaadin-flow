package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum AlignSelf {
    AUTO(CssClasses.CLASS_SELF_AUTO),
    BASELINE(CssClasses.CLASS_SELF_BASELINE),
    CENTER(CssClasses.CLASS_SELF_CENTER),
    END(CssClasses.CLASS_SELF_END),
    START(CssClasses.CLASS_SELF_START),
    STRETCH(CssClasses.CLASS_SELF_STRETCH);

    private final String className;

    AlignSelf(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
