package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.ComponentView;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestComponentView {

    @Test
    void testDefaultClassName() {
        var view = new ComponentView();
        assertTrue(view.getClassNames().contains(CssClasses.CLASS_COMPONENT_VIEW));
    }

    @Test
    void testAddH2() {
        var view = new ComponentView();
        view.addH2("My Heading");
        assertEquals(1, view.getComponentCount());
        var h2 = view.getChildren().findFirst().orElseThrow();
        assertTrue(h2.getClassNames().contains(CssClasses.CLASS_COMPONENT_VIEW_HEADING));
    }

    @Test
    void testMultipleChildren() {
        var view = new ComponentView();
        view.addH2("Title");
        view.add(new Span("A"), new Span("B"));
        assertEquals(3, view.getComponentCount());
    }
}
