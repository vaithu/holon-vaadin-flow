package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.dependency.StyleSheet;

@StyleSheet("context://utilities.css")
public class ListItem extends Layout {

    private static final String CLASS_NAME = CssClasses.CLASS_LIST_ITEM;

    private Div prefix;
    private Div suffix;

    private Layout content;

    private NativeLabel primary;
    private NativeLabel secondary;

    public ListItem(String primary, String secondary) {
        addClassName(CLASS_NAME);
        addClassName(CssClasses.CLASS_UI_LIST_ITEM);

        this.primary = new NativeLabel(primary);
        this.secondary = new NativeLabel(secondary);
        this.secondary.addClassNames(CssClasses.CLASS_FONT_SIZE_SMALL, CssClasses.CLASS_COLOR_TEXT_SECONDARY);

        content = new Layout(this.primary, this.secondary);
        content.setClassName(CssClasses.CLASS_UI_LIST_ITEM_CONTENT);
        add(content);
    }

    public ListItem(String primary) {
        this(primary, "");
    }

    /* === PREFIX === */

    public ListItem(Component prefix, String primary, String secondary) {
        this(primary, secondary);
        setPrefix(prefix);
    }

    public ListItem(Component prefix, String primary) {
        this(prefix, primary, "");
    }

    /* === SUFFIX === */

    public ListItem(String primary, String secondary, Component suffix) {
        this(primary, secondary);
        setSuffix(suffix);
    }

    public ListItem(String primary, Component suffix) {
        this(primary, null, suffix);
    }

    /* === PREFIX & SUFFIX === */

    public ListItem(Component prefix, String primary, String secondary,
                    Component suffix) {
        this(primary, secondary);
        setPrefix(prefix);
        setSuffix(suffix);
    }

    public ListItem(Component prefix, String primary, Component suffix) {
        this(prefix, primary, "", suffix);
    }

    /* === MISC === */

    public Layout getContent() {
        return content;
    }

    public void setReverse(boolean reverse) {
        if (reverse) {
            content.addClassName(CssClasses.CLASS_UI_LIST_ITEM_CONTENT_REVERSE);
        } else {
            content.removeClassName(CssClasses.CLASS_UI_LIST_ITEM_CONTENT_REVERSE);
        }
    }

    public void setHorizontalPadding(boolean horizontalPadding) {
        if (horizontalPadding) {
            addClassName(CssClasses.CLASS_LIST_ITEM_NO_H_PADDING);
        } else {
            removeClassName(CssClasses.CLASS_LIST_ITEM_NO_H_PADDING);
        }
    }

    public void setPrimaryText(String text) {
        primary.setText(text);
    }

    /**
     * Sets the primary text from a {@link Localizable} descriptor.
     *
     * @param text localizable primary label (not null)
     */
    public void setPrimaryText(Localizable text) {
        primary.setText(resolve(text));
    }

    public NativeLabel getPrimary() {
        return primary;
    }

    public void setSecondaryText(String text) {
        secondary.setText(text);
    }

    /**
     * Sets the secondary text from a {@link Localizable} descriptor.
     *
     * @param text localizable secondary label (not null)
     */
    public void setSecondaryText(Localizable text) {
        secondary.setText(resolve(text));
    }

    private static String resolve(Localizable l) {
        return LocalizationProvider.localize(l)
                .orElseGet(() -> l.getMessage() != null ? l.getMessage() : "");
    }

    public void setPrefix(Component... components) {
        if (prefix == null) {
            prefix = new Div();
            prefix.setClassName(CLASS_NAME + CssClasses.CLASS_PREFIX);
            getElement().insertChild(0, prefix.getElement());
            getElement().setAttribute("with-prefix", true);
        }
        prefix.removeAll();
        prefix.add(components);
    }

    public void setSuffix(Component... components) {
        if (suffix == null) {
            suffix = new Div();
            suffix.setClassName(CLASS_NAME + CssClasses.CLASS_SUFFIX);
            getElement().insertChild(getElement().getChildCount(),
                    suffix.getElement());
            getElement().setAttribute("with-suffix", true);
        }
        suffix.removeAll();
        suffix.add(components);
    }

    public void setDividerVisible(boolean visible) {
        if (visible) {
            getElement().setAttribute("with-divider", true);
        } else {
            getElement().removeAttribute("with-divider");
        }
    }

}
