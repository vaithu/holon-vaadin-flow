package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasComponentsConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;

import com.holonplatform.vaadin.flow.internal.components.builders.DefaultLayoutConfigurator;
import com.holonplatform.vaadin.flow.internal.utility.*;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.vaadin.flow.component.Component;

public interface LayoutConfigurator<C extends LayoutConfigurator<C>> extends ComponentConfigurator<C>,
        HasSizeConfigurator<C>, HasStyleConfigurator<C>, HasComponentsConfigurator<C>  {

    C alignItems(AlignItems alignItems);

    C alignSelf(AlignSelf alignSelf);

    C boxSizing(BoxSizing boxSizing);

    C display(Display display);

    C flex();

    C display(Breakpoint breakpoint, Display display);

    C display(ViewMode viewMode, Display display);

    C flexDirection(FlexDirection flexDirection);

    C flexDirection(Breakpoint breakpoint, FlexDirection flexDirection);

    C flexDirection(ViewMode viewMode, FlexDirection flexDirection);
    C flexBasis(String flexBasis, Component... components);

    C flexGrow();

    C flexGrow(Component... components);

    C flexWrap(FlexWrap flexWrap);
    /**
     * Sets both the column (horizontal) and row (vertical) gap between components.
     */
    C gap(Gap gap);
    /**
     * Sets the column (horizontal) gap between components.
     */
    C columnGap(Gap gap);
    /**
     * Sets the row (vertical) gap between components.
     */
    C rowGap(Gap gap);

    /**
     * Sets the default number of grid columns.
     */
    C columns(GridColumns gridColumns);

    /**
     * Sets the number of grid columns for a given breakpoint.
     */
    C columns(Breakpoint breakpoint, GridColumns gridColumns);
 /**
     * Sets the number of grid columns for a given breakpoint.
     */
    default C columns(ViewMode viewMode, GridColumns gridColumns) {
        return columns(viewMode.toBreakpoint(),gridColumns);
    }

    C columnSpan(ColumnSpan columnSpan, Component... components);

    /**
     * Sets the justify content property.
     */
    C justifyContent(JustifyContent justifyContent);

    /**
     * Sets the line clamp property.
     */
    C lineClamp(LineClamp lineClamp);

    /**
     * Sets the overflow property.
     */
    C overflow(Overflow overflow);

    C position(Position position);

    default C spacing() {
        return gap(Gap.MEDIUM);
    }

    default C padding() {
        com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport.require("utilities.css");
        return styleName(CssClasses.CLASS_PADDING_MEDIUM);
    }

    default C addAndExpand(Component component) {
        return add(component).flexGrow(component);
    }

    default C horizontal() {
        return flex().flexDirection(FlexDirection.ROW);
    }

    default C vertical() {
        return

                flex().flexDirection(FlexDirection.COLUMN);
    }

    /**
     * Centers all children along both axes — shorthand for
     * {@code alignItems(AlignItems.CENTER).justifyContent(JustifyContent.CENTER)}.
     * <p>
     * Common use cases: hero sections, empty states, loading spinners, icon + label pairs.
     */
    default C center() {
        return alignItems(AlignItems.CENTER).justifyContent(JustifyContent.CENTER);
    }

    /**
     * Enables automatic scrolling when content overflows — shorthand for {@code overflow(Overflow.AUTO)}.
     * <p>
     * Pair with {@link #maxHeight(String)} or {@link #height(String)} to define the scroll boundary.
     * Common use cases: scrollable sidebars, data panels, dialog bodies.
     */
    default C scrollable() {
        return overflow(Overflow.AUTO);
    }

    /**
     * Wrapping horizontal flex row — shorthand for {@code horizontal().flexWrap(FlexWrap.WRAP)}.
     * <p>
     * Common use cases: tag clouds, filter chip rows, badge lists, technology stacks.
     */
    default C wrap() {
        return horizontal().flexWrap(FlexWrap.WRAP);
    }

    /**
     * Applies a semantic background colour from the Aura theme token system.
     * The class name resolves via the active theme so colours update automatically on theme change.
     *
     * @param background the background colour to apply (not null)
     */
    default C background(com.holonplatform.vaadin.flow.components.utils.Color.Background background) {
        return styleName(background.getClassName());
    }

    /**
     * Applies a semantic text colour from the Aura theme token system.
     *
     * @param color the text colour to apply (not null)
     */
    default C textColor(com.holonplatform.vaadin.flow.components.utils.Color.Text color) {
        return styleName(color.getClassName());
    }

    /**
     * Get a new {@link LayoutConfigurator} for given component.
     *
     * @param component The component to create (not null)
     * @return A new {@link LayoutConfigurator}
     */
    static LayoutConfigurator.BaseLayoutConfigurator configure(Layout component) {
        return new DefaultLayoutConfigurator(component);
    }

    /**
     * Base configurator.
     */
    interface BaseLayoutConfigurator extends LayoutConfigurator<LayoutConfigurator.BaseLayoutConfigurator> {

    }
}
