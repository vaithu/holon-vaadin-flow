package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.support.ColSpan;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv.GridEntry;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.html.Div;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestResponsiveDivLayouts {

    @Test
    public void testColumnsShortcut() {
        final ResponsiveDiv div = Responsive.grid().columns(2, 3, 5).build();
        assertTrue(div.getClassNames().containsAll(
                java.util.List.of("grid", "grid-cols-2", "md:grid-cols-3", "lg:grid-cols-5")));
    }

    @Test
    public void testGridEntryMultipleBreakpoints() {
        final Div c = new Div();
        Responsive.grid().add(GridEntry.of(c).span(ViewMode.MOBILE, 2).span(ViewMode.DESKTOP, ColSpan.COL_3));
        assertTrue(c.getClassNames().containsAll(java.util.List.of("sm:col-span-2", "lg:col-span-3")));
    }

    @Test
    public void testFullWidthBelow() {
        final Div c = new Div();
        Responsive.grid().add(GridEntry.of(c).fullWidthBelow(ViewMode.DESKTOP));
        assertTrue(c.getClassNames().containsAll(java.util.List.of("col-span-full", "lg:col-span-1")));
    }

    @Test
    public void testStatRow() {
        final Div a = new Div();
        final Div wide = new Div();
        final ResponsiveDiv row = Responsive.statRow(a).minTileWidth(200).wideLast(wide).build();
        assertTrue(row.getClassNames().contains(CssClasses.CLASS_FLUID));
        assertEquals("200px", row.getStyle().get("--fluid-min"));
        assertTrue(wide.getClassNames().containsAll(java.util.List.of("fluid-wide", "lg:fluid-auto")));
        assertEquals(2, row.getChildren().count());
    }
}
