package com.holonplatform.vaadin.flow;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/**
 * A stacked two-line label component with a primary (top) and secondary
 * (bottom) span. Styled via {@code double-label.css}.
 *
 * <p>BEM root: {@code .double-label}</p>
 *
 * @since 10.0.0
 */
@StyleSheet("context://double-label.css")
public class DoubleLabel extends Div {

    private final Span spanTop;
    private final Span spanBottom;

    /**
     * Creates a new {@link DoubleLabel} with the given top and bottom text.
     *
     * @param titleTop    primary (top) label text
     * @param titleBottom secondary (bottom) label text
     */
    public DoubleLabel(String titleTop, String titleBottom) {
        addClassName(CssClasses.CLASS_DOUBLE_LABEL);

        spanTop = new Span(titleTop);
        spanTop.addClassName(CssClasses.CLASS_DOUBLE_LABEL_TOP);
        spanBottom = new Span(titleBottom);
        spanBottom.addClassName(CssClasses.CLASS_DOUBLE_LABEL_BOTTOM);

        add(spanTop, spanBottom);
    }

    /**
     * Creates a new {@link DoubleLabel} from {@link Localizable} descriptors.
     * Each label is resolved at construction time and re-resolved on locale change.
     *
     * @param titleTop    primary (top) localizable label
     * @param titleBottom secondary (bottom) localizable label
     */
    public DoubleLabel(Localizable titleTop, Localizable titleBottom) {
        addClassName(CssClasses.CLASS_DOUBLE_LABEL);

        spanTop = new Span(resolve(titleTop));
        spanTop.addClassName(CssClasses.CLASS_DOUBLE_LABEL_TOP);
        spanBottom = new Span(resolve(titleBottom));
        spanBottom.addClassName(CssClasses.CLASS_DOUBLE_LABEL_BOTTOM);

        add(spanTop, spanBottom);
    }

    // -----------------------------------------------------------------------
    // Alignment modifiers
    // -----------------------------------------------------------------------

    /** Aligns both spans to the left (flex-start). */
    public void setAlignLeft() {
        addClassName(CssClasses.CLASS_DOUBLE_LABEL_ALIGN_LEFT);
    }

    /** Aligns both spans to the centre (default). */
    public void setAlignCenter() {
        removeClassName(CssClasses.CLASS_DOUBLE_LABEL_ALIGN_LEFT);
    }

    // -----------------------------------------------------------------------
    // Width modifiers
    // -----------------------------------------------------------------------

    /** Sets a fixed 300 px flex-basis (no grow). */
    public void setFixedWidth() {
        addClassName(CssClasses.CLASS_DOUBLE_LABEL_FIXED_WIDTH);
        removeClassName(CssClasses.CLASS_DOUBLE_LABEL_GROW);
    }

    /** Allows the component to grow to fill its flex container. */
    public void setGrow() {
        addClassName(CssClasses.CLASS_DOUBLE_LABEL_GROW);
        removeClassName(CssClasses.CLASS_DOUBLE_LABEL_FIXED_WIDTH);
    }

    // -----------------------------------------------------------------------
    // Border modifier
    // -----------------------------------------------------------------------

    /** Removes the bottom border separator. */
    public void setNoBorder() {
        addClassName(CssClasses.CLASS_DOUBLE_LABEL_NO_BORDER);
    }

    // -----------------------------------------------------------------------
    // Accessors
    // -----------------------------------------------------------------------

    public Span getSpanTop() {
        return spanTop;
    }

    public Span getSpanBottom() {
        return spanBottom;
    }

    public void setTitleTop(String title) {
        spanTop.setText(title);
    }

    /**
     * Sets the top label from a {@link Localizable} descriptor.
     * Re-resolved on each locale change.
     *
     * @param title localizable top label
     */
    public void setTitleTop(Localizable title) {
        spanTop.setText(resolve(title));
    }

    public void setTitleBottom(String title) {
        spanBottom.setText(title);
    }

    /**
     * Sets the bottom label from a {@link Localizable} descriptor.
     * Re-resolved on each locale change.
     *
     * @param title localizable bottom label
     */
    public void setTitleBottom(Localizable title) {
        spanBottom.setText(resolve(title));
    }

    private static String resolve(Localizable l) {
        if (l == null) return "";
        return LocalizationProvider.localize(l)
                .orElseGet(() -> l.getMessage() != null ? l.getMessage() : "");
    }

    public void addClassNamesToSpans(String... classNames) {
        spanTop.addClassNames(classNames);
        spanBottom.addClassNames(classNames);
    }

}
