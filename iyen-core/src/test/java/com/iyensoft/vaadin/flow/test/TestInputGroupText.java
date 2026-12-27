package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.InputGroupText;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestInputGroupText {

    @Test
    void testDefaultClassName() {
        var text = new InputGroupText();
        assertTrue(text.getClassNames().contains(CssClasses.CLASS_INPUT_GROUP_TEXT));
    }

    @Test
    void testWithText() {
        var text = new InputGroupText("@");
        assertTrue(text.getClassNames().contains(CssClasses.CLASS_INPUT_GROUP_TEXT));
    }

    @Test
    void testWithNullText() {
        var text = new InputGroupText((String) null);
        assertTrue(text.getClassNames().contains(CssClasses.CLASS_INPUT_GROUP_TEXT));
    }

    @Test
    void testWithComponents() {
        var text = new InputGroupText(new Span("$"), new Span("USD"));
        assertTrue(text.getClassNames().contains(CssClasses.CLASS_INPUT_GROUP_TEXT));
    }
}
