package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.utils.Font;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TestHighlight {

    private static Object slot(Highlight highlight, String name) throws Exception {
        var field = Highlight.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(highlight);
    }

    @Test
    void optionalSlotsAreCreatedOnlyWhenDeclaredAndDiscardedWhenCleared() throws Exception {
        var highlight = new Highlight("Revenue", "$42,000");
        String[] slots = {"cardHeader", "cardHeaderIcon", "cardHeaderAction", "prefix", "suffix",
                "subheading", "details", "sparkline", "footer", "progressLabel", "progressBar"};
        for (String name : slots) assertNull(slot(highlight, name), name);
        highlight.setCardHeader(new Span("Icon"), null);
        assertNotNull(slot(highlight, "cardHeaderIcon"));
        assertNull(slot(highlight, "cardHeaderAction"));
        highlight.setCardHeader(null, new Span("Action"));
        assertNull(slot(highlight, "cardHeaderIcon"));
        assertNotNull(slot(highlight, "cardHeaderAction"));
        highlight.setPrefix(new Span("Prefix"));
        highlight.setSuffix(new Span("Suffix"));
        highlight.setSubheading("Monthly");
        highlight.setDetails(new Span("Details"));
        highlight.setSparkline(new Span("Chart"));
        highlight.setCardHeader(null, null);
        highlight.setPrefix();
        highlight.setSuffix();
        highlight.setSubheading("");
        highlight.setDetails();
        highlight.setSparkline(null);
        for (String name : slots) assertNull(slot(highlight, name), name);
        assertEquals(1, highlight.getChildren().count());
        highlight.setSubheading("Restored");
        assertNotNull(slot(highlight, "subheading"));
    }

    @Test
    void progressLabelDoesNotCreateAHiddenProgressBar() throws Exception {
        var highlight = new Highlight("Revenue", "$42,000");
        highlight.setProgressLabel("Ready");
        assertNotNull(slot(highlight, "progressLabel"));
        assertNull(slot(highlight, "progressBar"));
        highlight.setProgressLabel("");
        assertNull(slot(highlight, "progressLabel"));
        assertNull(slot(highlight, "footer"));
        highlight.setProgress(0.4);
        assertNotNull(slot(highlight, "progressBar"));
        assertNull(slot(highlight, "progressLabel"));
        highlight.setProgressLabel("40%");
        var footer = (com.vaadin.flow.component.Component) slot(highlight, "footer");
        assertSame(slot(highlight, "progressLabel"), footer.getChildren().findFirst().orElseThrow());
        highlight.setProgressLabel("");
        assertNotNull(slot(highlight, "footer"));
        assertEquals(1, footer.getChildren().count());
    }

    @Test
    void testBasicConstructor() {
        var h = new Highlight("Revenue", "$42,000");
        assertTrue(h.getClassNames().contains(CssClasses.CLASS_HIGHLIGHT));
    }

    @Test
    void testConstructorWithPrefix() {
        var icon = new Span("$");
        var h = new Highlight(icon, "Revenue", "$42,000");
        assertTrue(h.getClassNames().contains(CssClasses.CLASS_HIGHLIGHT));
    }

    @Test
    void testConstructorWithSuffix() {
        var suffix = new Span("+12%");
        var h = new Highlight("Revenue", "$42,000", suffix);
        assertTrue(h.getClassNames().contains(CssClasses.CLASS_HIGHLIGHT));
    }

    @Test
    void testConstructorWithPrefixAndSuffix() {
        var prefix = new Span("$");
        var suffix = new Span("+12%");
        var h = new Highlight(prefix, "Revenue", "$42,000", suffix);
        assertTrue(h.getClassNames().contains(CssClasses.CLASS_HIGHLIGHT));
    }

    @Test
    void testSetHeading() {
        var h = new Highlight("Revenue", "$42,000");
        h.setHeading("Expenses");
        // no exception
    }

    @Test
    void testSetValue() {
        var h = new Highlight("Revenue", "$42,000");
        h.setValue("$50,000");
        // no exception
    }

    @Test
    void testSetValueFontSize() {
        var h = new Highlight("Revenue", "$42,000");
        h.setValueFontSize(Font.Size.XLARGE);
        h.setValueFontSize(Font.Size.SMALL); // replaces previous
    }

    @Test
    void testSetDetails() {
        var h = new Highlight("Revenue", "$42,000");
        h.setDetails(new Span("vs last month"), new Span("+12%"));
        // details should be visible
    }

    @Test
    void testSetDetailsNull() {
        var h = new Highlight("Revenue", "$42,000");
        h.setDetails((com.vaadin.flow.component.Component[]) null);
        // no exception
    }

    @Test
    void testSetPrefix() {
        var h = new Highlight("Revenue", "$42,000");
        h.setPrefix(new Span("icon"));
        h.setPrefix((com.vaadin.flow.component.Component[]) null); // clear
    }

    @Test
    void testSetSuffix() {
        var h = new Highlight("Revenue", "$42,000");
        h.setSuffix(new Span("badge"));
        h.setSuffix((com.vaadin.flow.component.Component[]) null); // clear
    }

    @Test
    void testSetHeadingLevel() {
        var h = new Highlight("Revenue", "$42,000");
        h.setHeadingLevel(HeadingLevel.H1);
        h.setHeadingLevel(HeadingLevel.H4);
    }
}
