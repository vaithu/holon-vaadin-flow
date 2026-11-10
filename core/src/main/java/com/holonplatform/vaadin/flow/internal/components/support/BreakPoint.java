package com.holonplatform.vaadin.flow.internal.components.support;

import com.holonplatform.vaadin.flow.components.support.Breakpoints;

/**
 * {@code FormLayout} responsive-step widths, aligned with the shared {@link Breakpoints} scale.
 */
public enum BreakPoint {

    BREAKPOINT_XS ( "0px"),
    BREAKPOINT_SM ( Breakpoints.px(Breakpoints.SM)),
    BREAKPOINT_MD ( Breakpoints.px(Breakpoints.MD)),
    BREAKPOINT_LG ( Breakpoints.px(Breakpoints.LG)),
    BREAKPOINT_XL ( Breakpoints.px(Breakpoints.XL)),
    BREAKPOINT_XXL ( Breakpoints.px(Breakpoints.XXL));

    private final String size;

    BreakPoint(String size) {
        this.size = size;
    }

    public String getSize() {
        return size;
    }

    @Override
    public String toString() {
        return "BreakPoint{" +
                "size='" + size + '\'' +
                '}';
    }
}
