package com.holonplatform.vaadin.flow.internal.utility;

import com.holonplatform.vaadin.flow.components.CssClasses;

public enum Flex {
    ONE(CssClasses.CLASS_FLEX_1),
    AUTO(CssClasses.CLASS_FLEX_AUTO),
    NONE(CssClasses.CLASS_FLEX_NONE),
    GROW(CssClasses.CLASS_FLEX_GROW),
    GROW_NONE(CssClasses.CLASS_FLEX_GROW_0),
    SHRINK(CssClasses.CLASS_FLEX_SHRINK),
    SHRINK_NONE(CssClasses.CLASS_FLEX_SHRINK_0);

    private final String value;

    Flex(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}