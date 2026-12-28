package com.holonplatform.vaadin.flow.test;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.ColumnBuilder;
import com.holonplatform.vaadin.flow.components.builders.RowBuilder;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link RowBuilder}.
 */
class TestRowBuilder {

    @Test
    void create_returnsNonNull() {
        assertNotNull(RowBuilder.create());
    }

    @Test
    void build_default_hasDivWithRowClass() {
        Div div = RowBuilder.create().build();
        assertNotNull(div);
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_ROW));
    }

    @Test
    void add_components() {
        Span span = new Span("content");
        Div div = RowBuilder.create().add(span).build();
        assertEquals(1, div.getComponentCount());
    }

    @Test
    void add_columnBuilders() {
        ColumnBuilder col1 = ColumnBuilder.create().span(6);   // col-span-6
        ColumnBuilder col2 = ColumnBuilder.create().span(6);   // col-span-6
        Div div = RowBuilder.create().add(col1, col2).build();
        assertEquals(2, div.getComponentCount());
        assertTrue(div.getComponentAt(0).getElement().getClassList().contains(CssClasses.CLASS_COL_SPAN_6));
        assertTrue(div.getComponentAt(1).getElement().getClassList().contains(CssClasses.CLASS_COL_SPAN_6));
    }

    @Test
    void remove_component() {
        Span span = new Span("content");
        RowBuilder builder = RowBuilder.create();
        builder.add(span);
        builder.remove(span);
        assertEquals(0, builder.build().getComponentCount());
    }

    @Test
    void styleName_addsClassName() {
        assertTrue(RowBuilder.create().styleName(CssClasses.CLASS_MY_ROW).build().getClassNames().contains(CssClasses.CLASS_MY_ROW));
    }

    @Test
    void styleNames_addsMultipleClassNames() {
        Div div = RowBuilder.create().styleNames(CssClasses.CLASS_ROW_A, CssClasses.CLASS_ROW_B).build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_ROW_A));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_ROW_B));
    }

    @Test
    void getComponent_returnsDiv() {
        assertNotNull(RowBuilder.create().getComponent());
    }

    @Test
    void getElement_returnsElement() {
        assertNotNull(RowBuilder.create().getElement());
    }

    // --- gridColumns API ---

    @Test
    void gridColumns_base_addsGridColsClass() {
        Div div = RowBuilder.create().gridColumns(3).build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_ROW));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_GRID_COLS_3));
    }

    @Test
    void gridColumns_viewMode_addsResponsiveClass() {
        Div div = RowBuilder.create().gridColumns(ViewMode.DESKTOP, 3).build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_LG_GRID_COLS_3));
    }

    @Test
    void gridColumns_responsiveChain() {
        Div div = RowBuilder.create()
                .gridColumns(1)
                .gridColumns(ViewMode.TABLET, 2)
                .gridColumns(ViewMode.DESKTOP, 3)
                .build();
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_GRID_COLS_1));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_MD_GRID_COLS_2));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_LG_GRID_COLS_3));
    }

    @Test
    void fluent_chain_fullExample() {
        Div div = RowBuilder.create()
                .styleName(CssClasses.CLASS_MY_ROW)
                .add(new Span("cell1"))
                .add(ColumnBuilder.create().at(ViewMode.TABLET, 6))
                .build();
        assertNotNull(div);
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_ROW));
        assertTrue(div.getClassNames().contains(CssClasses.CLASS_MY_ROW));
        assertEquals(2, div.getComponentCount());
    }
}
