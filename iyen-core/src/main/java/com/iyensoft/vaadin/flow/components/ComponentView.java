package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Main;

@StyleSheet("context://component-view.css")
public class ComponentView extends Main {

    public ComponentView() {
        addClassName(CssClasses.CLASS_COMPONENT_VIEW);
    }

    public void addH2(String text) {
        H2 h2 = new H2(text);
        h2.addClassName(CssClasses.CLASS_COMPONENT_VIEW_HEADING);
        add(h2);
    }

}