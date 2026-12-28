package com.holonplatform.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.DoubleLabel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestDoubleLabel {

    @Test
    void testConstruction() {
        var dl = new DoubleLabel("Top", "Bottom");
        assertTrue(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL));
        assertNotNull(dl.getSpanTop());
        assertNotNull(dl.getSpanBottom());
    }

    @Test
    void testSpanClassNames() {
        var dl = new DoubleLabel("Top", "Bottom");
        assertTrue(dl.getSpanTop().getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_TOP));
        assertTrue(dl.getSpanBottom().getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_BOTTOM));
    }

    @Test
    void testSetAlignLeft() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setAlignLeft();
        assertTrue(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_ALIGN_LEFT));
        assertFalse(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_ALIGN_CENTER));
    }

    @Test
    void testSetAlignCenter() {
        // Center is the default: setAlignCenter() removes the left-alignment modifier.
        // No explicit "double-label--align-center" class is added (CSS default handles it).
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setAlignLeft();
        dl.setAlignCenter();
        assertFalse(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_ALIGN_LEFT),
                "setAlignCenter() must remove the left-alignment modifier");
    }

    @Test
    void testSetFixedWidth() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setFixedWidth();
        assertTrue(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_FIXED_WIDTH));
        assertFalse(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_GROW));
    }

    @Test
    void testSetGrow() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setFixedWidth();
        dl.setGrow();
        assertTrue(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_GROW));
        assertFalse(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_FIXED_WIDTH));
    }

    @Test
    void testSetNoBorder() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setNoBorder();
        assertTrue(dl.getClassNames().contains(CssClasses.CLASS_DOUBLE_LABEL_NO_BORDER));
    }

    @Test
    void testSetTitleTop() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setTitleTop("New Top");
        assertEquals("New Top", dl.getSpanTop().getText());
    }

    @Test
    void testSetTitleBottom() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.setTitleBottom("New Bottom");
        assertEquals("New Bottom", dl.getSpanBottom().getText());
    }

    @Test
    void testAddClassNamesToSpans() {
        var dl = new DoubleLabel("Top", "Bottom");
        dl.addClassNamesToSpans("custom-class");
        assertTrue(dl.getSpanTop().getClassNames().contains(CssClasses.CLASS_CUSTOM_CLASS));
        assertTrue(dl.getSpanBottom().getClassNames().contains(CssClasses.CLASS_CUSTOM_CLASS));
    }
}
