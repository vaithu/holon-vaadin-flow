package com.iyensoft.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.DivBuilder;
import com.iyensoft.vaadin.flow.components.builders.DivConfigurator;
import com.holonplatform.vaadin.flow.internal.utility.ColumnSpan;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DivBuilder} and the {@link DivConfigurator} infrastructure.
 */
class TestDivBuilder {

    // =========================================================================
    // Factory
    // =========================================================================

    @Test
    void create_returnsNonNull() {
        assertNotNull(DivBuilder.create());
    }

    // =========================================================================
    // Build — empty div
    // =========================================================================

    @Test
    void build_empty_returnsDiv() {
        Div div = DivBuilder.create().build();
        assertNotNull(div);
    }

    // =========================================================================
    // content — components
    // =========================================================================

    @Test
    void add_components_addsChildren() {
        Div div = DivBuilder.create()
                .add(new Span("A"), new Span("B"))
                .build();
        assertEquals(2, div.getChildren().count());
    }

    @Test
    void add_text_addsText() {
        Div div = DivBuilder.create()
                .add("Hello")
                .build();
        assertNotNull(div);
    }

    @Test
    void addComponentAsFirst_addsAtStart() {
        Div div = DivBuilder.create()
                .add(new Span("Second"))
                .addComponentAsFirst(new Span("First"))
                .build();
        assertEquals(2, div.getChildren().count());
    }

    @Test
    void addComponentAtIndex_addsAtIndex() {
        Div div = DivBuilder.create()
                .add(new Span("A"))
                .addComponentAtIndex(0, new Span("Before A"))
                .build();
        assertEquals(2, div.getChildren().count());
    }

    // =========================================================================
    // content — with title
    // =========================================================================

    @Test
    void add_titleAndComponents_addsTitleAndContent() {
        Div div = DivBuilder.create()
                .add("Section Title", new Paragraph("Content"))
                .build();
        assertTrue(div.getChildren().count() >= 2);
    }

    // =========================================================================
    // card
    // =========================================================================

    @Test
    void card_addsCardClass() {
        Div div = DivBuilder.create()
                .card()
                .build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_CARD_2));
    }

    // =========================================================================
    // responsive
    // =========================================================================

    @Test
    void responsive_addsResponsiveClass() {
        Div div = DivBuilder.create()
                .responsive()
                .build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_DIV_RESPONSIVE));
    }

    // =========================================================================
    // gridLayout — int columns
    // =========================================================================

    @Test
    void gridLayout_intColumns_addsGridClasses() {
        Div div = DivBuilder.create()
                .gridLayout(3)
                .build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_DIV_GRID));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_GRID_COLS_3));
    }

    // =========================================================================
    // gridLayout — string styles
    // =========================================================================

    @Test
    void gridLayout_stringStyles_addsGridAndStyles() {
        Div div = DivBuilder.create()
                .gridLayout("custom-grid", "gap-m")
                .build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_DIV_GRID));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_CUSTOM_GRID));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_GAP_M));
    }

    // =========================================================================
    // content — with column span
    // =========================================================================

    @Test
    void add_intColumnSpan_appliesSpanClass() {
        Span child = new Span("Wide");
        DivBuilder.create()
                .gridLayout(4)
                .add(2, child)
                .build();
        assertTrue(child.getClassNames().contains(CssClasses.CLASS_COL_SPAN_2));
    }

    @Test
    void add_columnSpanEnum_appliesSpanClass() {
        Span child = new Span("Wide");
        DivBuilder.create()
                .gridLayout(6)
                .add(ColumnSpan.COLUMN_SPAN_3, child)
                .build();
        assertTrue(child.getClassNames().contains(CssClasses.CLASS_COL_SPAN_3));
    }

    // =========================================================================
    // horizontalRule
    // =========================================================================

    @Test
    void horizontalRule_addsSeparator() {
        Div div = DivBuilder.create()
                .add(new Span("Above"))
                .horizontalRule()
                .add(new Span("Below"))
                .build();
        assertTrue(div.getChildren().count() >= 3);
    }

    @Test
    void horizontalRule_withStyles_addsSeparator() {
        Div div = DivBuilder.create()
                .horizontalRule("custom-rule")
                .build();
        assertTrue(div.getChildren().count() >= 1);
    }

    @Test
    void horizontalRule_withSize_addsSeparator() {
        Div div = DivBuilder.create()
                .horizontalRule(2, "thick-rule")
                .build();
        assertTrue(div.getChildren().count() >= 1);
    }

    // =========================================================================
    // title — string
    // =========================================================================

    @Test
    void title_string_addsH4() {
        Div div = DivBuilder.create()
                .title("My Section")
                .build();
        assertTrue(div.getChildren().count() >= 1);
    }

    // =========================================================================
    // Inherited ComponentConfigurator
    // =========================================================================

    @Test
    void id_setsComponentId() {
        Div div = DivBuilder.create()
                .id("my-div")
                .build();
        assertTrue(div.getId().isPresent());
        assertEquals("my-div", div.getId().get());
    }

    @Test
    void visible_false_hidesDiv() {
        Div div = DivBuilder.create()
                .visible(false)
                .build();
        assertFalse(div.isVisible());
    }

    @Test
    void styleName_addsClassName() {
        Div div = DivBuilder.create()
                .styleName(CssClasses.CLASS_CUSTOM_DIV)
                .build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_CUSTOM_DIV));
    }

    @Test
    void enabled_false_disables() {
        Div div = DivBuilder.create()
                .enabled(false)
                .build();
        assertFalse(div.isEnabled());
    }

    // =========================================================================
    // configure (formerly withPostProcessor)
    // =========================================================================

    @Test
    void configure_callsConfigurator() {
        AtomicBoolean called = new AtomicBoolean(false);
        DivBuilder.create()
                .configure(cfg -> called.set(true))
                .build();
        assertTrue(called.get());
    }

    // =========================================================================
    // DivConfigurator.configure — existing instance
    // =========================================================================

    @Test
    void configure_returnsNonNull() {
        assertNotNull(DivConfigurator.configure(new Div()));
    }

    @Test
    void configure_mutatesExisting() {
        Div div = new Div();
        DivConfigurator.configure(div)
                .card()
                .add(new Span("Content"));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_CARD_2));
        assertTrue(div.getChildren().count() >= 1);
    }

    // =========================================================================
    // Fluent chain
    // =========================================================================

    @Test
    void fluentChain_appliesAll() {
        Div div = DivBuilder.create()
                .id("panel")
                .card()
                .responsive()
                .add(new Span("Content"))
                .styleName(CssClasses.CLASS_EXTRA)
                .build();

        assertEquals("panel", div.getId().orElse(""));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_CARD_2));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_DIV_RESPONSIVE));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_EXTRA));
    }
}
