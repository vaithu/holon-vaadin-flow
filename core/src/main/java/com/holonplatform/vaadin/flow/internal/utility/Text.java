package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum Text {
    HEADER(CssClasses.CLASS_COLOR_TEXT_HEADER),
    BODY(CssClasses.CLASS_COLOR_TEXT_BODY),
    SECONDARY(CssClasses.CLASS_COLOR_TEXT_SECONDARY),
    TERTIARY(CssClasses.CLASS_COLOR_TEXT_TERTIARY),
    DISABLED(CssClasses.CLASS_COLOR_TEXT_DISABLED),
    PRIMARY(CssClasses.CLASS_COLOR_TEXT_PRIMARY),
    PRIMARY_CONTRAST(CssClasses.CLASS_COLOR_TEXT_PRIMARY_CONTRAST),
    ERROR(CssClasses.CLASS_COLOR_TEXT_ERROR),
    ERROR_CONTRAST(CssClasses.CLASS_COLOR_TEXT_ERROR_CONTRAST),
    SUCCESS(CssClasses.CLASS_COLOR_TEXT_SUCCESS),
    SUCCESS_CONTRAST(CssClasses.CLASS_COLOR_TEXT_SUCCESS_CONTRAST);

    private final String className;

    Text(String className) {
        this.className = className;
    }

    public String getClassName() {
        return this.className;
    }
}
