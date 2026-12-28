package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.ColumnBuilder;
import com.holonplatform.vaadin.flow.components.support.ColSpan;
import com.holonplatform.vaadin.flow.internal.components.DefaultXPanel;
import com.holonplatform.vaadin.flow.internal.components.LayoutDiv;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.dom.Element;

public class DefaultColumnBuilder implements ColumnBuilder {

    private final Div columnDiv;

    public DefaultColumnBuilder() {
        columnDiv = new LayoutDiv();
    }

    // -------------------------------------------------------------------------
    // Content
    // -------------------------------------------------------------------------

    @Override
    public ColumnBuilder column(String... styleNames) {
        columnDiv.addClassNames(styleNames);
        return this;
    }

    @Override
    public ColumnBuilder add(DefaultXPanel xPanel) {
        columnDiv.add(xPanel);
        return this;
    }

    @Override
    public ColumnBuilder add(Component... components) {
        columnDiv.add(components);
        return this;
    }

    @Override
    public Div build() {
        return columnDiv;
    }

    // -------------------------------------------------------------------------
    // Tailwind-style responsive span
    // -------------------------------------------------------------------------

    @Override
    public ColumnBuilder span(int span) {
        columnDiv.addClassName(CssClasses.CLASS_COL_SPAN + span);
        return this;
    }

    /** Equal-division: N items per row → span = 12 / itemsPerRow. */
    @Override
    public ColumnBuilder at(ViewMode mode, int itemsPerRow) {
        columnDiv.addClassName(mode.toCssClass(CssClasses.CLASS_COL_SPAN + (12 / itemsPerRow)));
        return this;
    }

    /** Asymmetric: explicit ColSpan constant → uses raw gridSpan directly. */
    @Override
    public ColumnBuilder at(ViewMode mode, ColSpan colSpan) {
        columnDiv.addClassName(mode.toCssClass(colSpan.getCssClass()));
        return this;
    }

    @Override
    public ColumnBuilder span(ColSpan colSpan) {
        columnDiv.addClassName(colSpan.getCssClass());
        return this;
    }

    // -------------------------------------------------------------------------
    // HasStyleConfigurator / HasComponent
    // -------------------------------------------------------------------------

    @Override
    public ColumnBuilder styleNames(String... styleNames) {
        columnDiv.addClassNames(styleNames);
        return this;
    }

    @Override
    public ColumnBuilder styleName(String styleName) {
        columnDiv.addClassName(styleName);
        return this;
    }

    @Override
    public Component getComponent() {
        return columnDiv;
    }

    @Override
    public Element getElement() {
        return columnDiv.getElement();
    }

}
