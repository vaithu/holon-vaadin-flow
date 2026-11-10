package com.holonplatform.vaadin.flow.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.components.support.Breakpoints;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.internal.components.support.BreakPoint;
import com.holonplatform.vaadin.flow.internal.lumo.Breakpoint;

class TestBreakpoints {

    @Test
    void widthTiersMatchCssPrefixes() {
        assertEquals(ViewMode.MOBILE, Breakpoints.viewMode(0));
        assertEquals(ViewMode.MOBILE, Breakpoints.viewMode(767));
        assertEquals(ViewMode.TABLET, Breakpoints.viewMode(768));
        assertEquals(ViewMode.TABLET, Breakpoints.viewMode(1023));
        assertEquals(ViewMode.DESKTOP, Breakpoints.viewMode(1024));
        assertEquals(ViewMode.LARGE_DESKTOP, Breakpoints.viewMode(1280));
        assertEquals(ViewMode.ULTRA_WIDE, Breakpoints.viewMode(1536));
    }

    @Test
    void viewModePrefixStartsAtItsBreakpoint() {
        for (int width : new int[] { 768, 1024, 1280, 1536 }) {
            ViewMode mode = Breakpoints.viewMode(width);
            assertEquals(width, mode.toBreakpoint().getMinWidth(), mode.name());
        }
    }

    @Test
    void postureAwareClassification() {
        assertEquals(ViewMode.MOBILE_PORTRAIT, Breakpoints.viewMode(390, 844, null));
        assertEquals(ViewMode.MOBILE_LANDSCAPE, Breakpoints.viewMode(844, 390, null));
        assertEquals(ViewMode.MOBILE_LANDSCAPE, Breakpoints.viewMode(390, 844, Boolean.TRUE));
        assertEquals(ViewMode.MOBILE_PORTRAIT, Breakpoints.viewMode(700, 900, null));
        assertEquals(ViewMode.TABLET, Breakpoints.viewMode(768, 1024, null));
        assertEquals(ViewMode.DESKTOP, Breakpoints.viewMode(1024, 768, null));
        // short desktop window is not a phone
        assertEquals(ViewMode.LARGE_DESKTOP, Breakpoints.viewMode(1280, 550, null));
    }

    @Test
    void isMobile() {
        assertTrue(Breakpoints.isMobile(767));
        assertFalse(Breakpoints.isMobile(768));
    }

    @Test
    void legacyEnumsShareTheScale() {
        assertEquals("640px", BreakPoint.BREAKPOINT_SM.getSize());
        assertEquals("768px", BreakPoint.BREAKPOINT_MD.getSize());
        assertEquals("1024px", BreakPoint.BREAKPOINT_LG.getSize());
        assertEquals("1280px", BreakPoint.BREAKPOINT_XL.getSize());
        assertEquals("1536px", BreakPoint.BREAKPOINT_XXL.getSize());
        assertEquals(640, Breakpoint.SMALL.getMinWidth());
        assertEquals(1536, Breakpoint.XXLARGE.getMinWidth());
    }
}
