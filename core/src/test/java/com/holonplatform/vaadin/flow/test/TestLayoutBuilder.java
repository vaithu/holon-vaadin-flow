package com.holonplatform.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.*;
import com.holonplatform.vaadin.flow.components.Layout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link LayoutBuilder} and the {@link Layout} component.
 */
class TestLayoutBuilder {

    // =========================================================================
    // Factory
    // =========================================================================

    @Test
    void create_empty_returnsNonNull() {
        assertNotNull(LayoutBuilder.create());
    }

    @Test
    void create_withComponents_returnsNonNull() {
        assertNotNull(LayoutBuilder.create(new Div("A"), new Span("B")));
    }

    // =========================================================================
    // Build
    // =========================================================================

    @Test
    void build_empty_returnsLayout() {
        Layout layout = LayoutBuilder.create().build();
        assertNotNull(layout);
    }

    @Test
    void build_withInitialComponents() {
        Layout layout = LayoutBuilder.create(new Div("A"), new Div("B")).build();
        assertEquals(2, layout.getComponentCount());
    }

    // =========================================================================
    // Add components
    // =========================================================================

    @Nested
    class AddTests {

        @Test
        void add_component() {
            Layout layout = LayoutBuilder.create()
                    .add(new Div("Child"))
                    .build();
            assertEquals(1, layout.getComponentCount());
        }

        @Test
        void add_text() {
            Layout layout = LayoutBuilder.create()
                    .add("Text content")
                    .build();
            assertNotNull(layout);
        }

        @Test
        void addComponentAsFirst() {
            Div first = new Div("First");
            Div second = new Div("Second");
            Layout layout = LayoutBuilder.create()
                    .add(second)
                    .addComponentAsFirst(first)
                    .build();
            assertSame(first, layout.getComponentAt(0));
        }

        @Test
        void addComponentAtIndex() {
            Div a = new Div("A");
            Div b = new Div("B");
            Div c = new Div("C");
            Layout layout = LayoutBuilder.create()
                    .add(a, c)
                    .addComponentAtIndex(1, b)
                    .build();
            assertSame(b, layout.getComponentAt(1));
        }
    }

    // =========================================================================
    // Display
    // =========================================================================

    @Test
    void display_flex() {
        Layout layout = LayoutBuilder.create()
                .display(Display.FLEX)
                .build();
        assertNotNull(layout);
    }

    @Test
    void flex_shortcut() {
        Layout layout = LayoutBuilder.create()
                .flex()
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // FlexDirection
    // =========================================================================

    @Test
    void flexDirection_column() {
        Layout layout = LayoutBuilder.create()
                .flexDirection(FlexDirection.COLUMN)
                .build();
        assertNotNull(layout);
    }

    @Test
    void flexDirection_row() {
        Layout layout = LayoutBuilder.create()
                .flexDirection(FlexDirection.ROW)
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // Gap
    // =========================================================================

    @Test
    void gap_sets() {
        Layout layout = LayoutBuilder.create()
                .gap(Gap.MEDIUM)
                .build();
        assertNotNull(layout);
    }

    @Test
    void columnGap_sets() {
        Layout layout = LayoutBuilder.create()
                .columnGap(Gap.LARGE)
                .build();
        assertNotNull(layout);
    }

    @Test
    void rowGap_sets() {
        Layout layout = LayoutBuilder.create()
                .rowGap(Gap.SMALL)
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // AlignItems / JustifyContent
    // =========================================================================

    @Test
    void alignItems_center() {
        Layout layout = LayoutBuilder.create()
                .alignItems(AlignItems.CENTER)
                .build();
        assertNotNull(layout);
    }

    @Test
    void justifyContent_between() {
        Layout layout = LayoutBuilder.create()
                .justifyContent(JustifyContent.BETWEEN)
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // Grid layout
    // =========================================================================

    @Test
    void columns_sets() {
        Layout layout = LayoutBuilder.create()
                .columns(GridColumns.COLUMNS_3)
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // FlexWrap
    // =========================================================================

    @Test
    void flexWrap_wrap() {
        Layout layout = LayoutBuilder.create()
                .flexWrap(FlexWrap.WRAP)
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // FlexGrow
    // =========================================================================

    @Test
    void flexGrow_noArgs() {
        Layout layout = LayoutBuilder.create()
                .flexGrow()
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // Overflow / Position
    // =========================================================================

    @Test
    void overflow_hidden() {
        Layout layout = LayoutBuilder.create()
                .overflow(Overflow.HIDDEN)
                .build();
        assertNotNull(layout);
    }

    @Test
    void position_relative() {
        Layout layout = LayoutBuilder.create()
                .position(Position.RELATIVE)
                .build();
        assertNotNull(layout);
    }

    // =========================================================================
    // Fluent chain
    // =========================================================================

    @Test
    void fluent_chain_fullExample() {
        Layout layout = LayoutBuilder.create()
                .display(Display.FLEX)
                .flexDirection(FlexDirection.ROW)
                .flexWrap(FlexWrap.WRAP)
                .gap(Gap.MEDIUM)
                .alignItems(AlignItems.CENTER)
                .justifyContent(JustifyContent.BETWEEN)
                .add(new Div("A"), new Div("B"))
                .styleName(CssClasses.CLASS_MY_LAYOUT)
                .build();
        assertNotNull(layout);
        assertEquals(2, layout.getComponentCount());
        assertTrue(layout.getClassNames().contains(CssClasses.CLASS_MY_LAYOUT));
    }

    // =========================================================================
    // Direction shortcuts and post-processors
    // =========================================================================

    @Test
    void horizontal_setsFlexRow() {
        Layout layout = LayoutBuilder.create().horizontal().build();
        assertTrue(layout.getClassNames().contains(Display.FLEX.getClassName()));
        assertTrue(layout.getClassNames().contains(FlexDirection.ROW.getClassName()));
    }

    @Test
    void vertical_setsFlexColumn_andReplacesDirection() {
        Layout layout = LayoutBuilder.create().horizontal().vertical().build();
        assertTrue(layout.getClassNames().contains(Display.FLEX.getClassName()));
        assertTrue(layout.getClassNames().contains(FlexDirection.COLUMN.getClassName()));
        assertFalse(layout.getClassNames().contains(FlexDirection.ROW.getClassName()));
    }

    @Test
    void create_default_hasNoDisplayClass() {
        Layout layout = LayoutBuilder.create().build();
        assertFalse(layout.getClassNames().contains(Display.FLEX.getClassName()));
    }

    @Test
    void alignItems_isReplaced_andReadable() {
        Layout layout = LayoutBuilder.create().alignItems(AlignItems.START).alignItems(AlignItems.CENTER).build();
        assertEquals(AlignItems.CENTER, layout.getAlignItems());
        assertFalse(layout.getClassNames().contains(AlignItems.START.getClassName()));
    }

    @Test
    void gap_setsColumnAndRowGapClasses() {
        Layout layout = LayoutBuilder.create().gap(Gap.MEDIUM).build();
        assertTrue(layout.getClassNames().contains(Gap.MEDIUM.getColumnGap().getClassName()));
        assertTrue(layout.getClassNames().contains(Gap.MEDIUM.getRowGap().getClassName()));
    }

    @Test
    void buildPostProcessor_isAppliedInOrder() {
        java.util.List<String> order = new java.util.ArrayList<>();
        Layout layout = LayoutBuilder.create()
                .withBuildPostProcessor(l -> order.add("first"))
                .withBuildPostProcessor(l -> { order.add("second"); l.getElement().setAttribute("data-testid", "x"); })
                .build();
        assertEquals(java.util.List.of("first", "second"), order);
        assertEquals("x", layout.getElement().getAttribute("data-testid"));
    }
}