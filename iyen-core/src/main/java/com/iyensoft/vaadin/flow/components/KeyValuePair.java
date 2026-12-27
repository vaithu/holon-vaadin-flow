package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.internal.utility.Breakpoint;
import com.holonplatform.vaadin.flow.internal.utility.FlexRowBreakpoint;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.Unit;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.DescriptionList;

@StyleSheet("context://key-value-pair.css")
public class KeyValuePair extends Layout {

    private FlexRowBreakpoint breakpoint;
    private KeyPosition keyPosition;

    private final DescriptionList.Term key;
    private final DescriptionList.Description value1;

    public KeyValuePair(String key, String value) {
        this(new Text(key), new Text(value));
    }

    public KeyValuePair(String key, Component value) {
        this(new Text(key), value);
    }

    public KeyValuePair(Component key, Component value) {
        this.key = new DescriptionList.Term(key);
        this.key.addClassName(CssClasses.CLASS_KEY_VALUE_PAIR_KEY);
        this.value1 = new DescriptionList.Description(value);
        this.value1.addClassName(CssClasses.CLASS_KEY_VALUE_PAIR_VALUE);
        add(this.key, this.value1);

        addClassName(CssClasses.CLASS_KEY_VALUE_PAIR);
        setBreakpoint(Breakpoint.MEDIUM);
        setColumnGap(com.holonplatform.vaadin.flow.internal.utility.Gap.MEDIUM);
        setKeyPosition(KeyPosition.SIDE);
        setKeyWidth(25, Unit.PERCENTAGE);
        setPosition(com.holonplatform.vaadin.flow.internal.utility.Position.RELATIVE);
    }

    /**
     * Determines when the key is positioned on top.
     * Only works with KeyPosition.SIDE. Otherwise, the key is always on top.
     */
    public void setBreakpoint(Breakpoint breakpoint) {
        if (this.breakpoint != null) {
            removeClassNames(this.breakpoint.getClassName());
        }
        this.breakpoint = breakpoint != null ? breakpoint.getFlexRowBreakpoint() : null;
        updateClassNames();
    }

    public void removeBreakpoint() {
        setBreakpoint(null);
    }

    public void setKeyPosition(KeyPosition keyPosition) {
        this.keyPosition = keyPosition;
        updateClassNames();
    }

    public void setKeyWidth(float width, Unit unit) {
        this.key.setMinWidth(width, unit);
        this.key.removeClassName(CssClasses.CLASS_KEY_VALUE_PAIR_KEY_GROW);
    }

    public void setKeyWidthFull() {
        this.key.setMinWidth(null);
        this.key.addClassName(CssClasses.CLASS_KEY_VALUE_PAIR_KEY_GROW);
    }

    public void removeHorizontalPadding() {
        removeClassName(CssClasses.CLASS_KEY_VALUE_PAIR_PADDED);
        addClassName(CssClasses.CLASS_KEY_VALUE_PAIR_NO_H_PADDING);
    }

    private void updateClassNames() {
        if (this.keyPosition != null) {
            if (this.keyPosition.equals(KeyPosition.SIDE)) {
                // If there's a breakpoint, we set the flex direction to column
                // because our responsive styles are mobile-first.
                if (this.breakpoint != null) {
                    setFlexDirection(com.holonplatform.vaadin.flow.internal.utility.FlexDirection.COLUMN);
                    addClassNames(this.breakpoint.getClassName());
                } else {
                    setFlexDirection(com.holonplatform.vaadin.flow.internal.utility.FlexDirection.ROW);
                }
            } else {
                setFlexDirection(com.holonplatform.vaadin.flow.internal.utility.FlexDirection.COLUMN);
                if (this.breakpoint != null) {
                    removeClassNames(this.breakpoint.getClassName());
                }
            }
        }
    }

    public enum KeyPosition {
        SIDE, TOP
    }

}
