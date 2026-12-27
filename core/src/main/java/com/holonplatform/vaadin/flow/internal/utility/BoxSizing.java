package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum BoxSizing {
    BORDER(CssClasses.CLASS_BOX_BORDER),
    CONTENT(CssClasses.CLASS_BOX_CONTENT);

    private final String className;

    BoxSizing(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
