package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.data.service.ProductService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

/**
 * Standalone page (no main layout) that renders one {@link ResponsiveLayoutCases} case, e.g.
 * {@code /responsive-layouts-preview?case=users-stats}. It is loaded inside the fixed-width
 * frames of {@link ResponsiveLayoutsDemoView}, so the real viewport media queries apply.
 */
@PageTitle("Responsive layout preview")
@Route("responsive-layouts-preview")
@StyleSheet("context://responsive-layouts-demo.css")
public class ResponsiveLayoutsPreviewView extends Div implements BeforeEnterObserver {

    private final transient ProductService productService;

    public ResponsiveLayoutsPreviewView(ProductService productService) {
        this.productService = productService;
        addClassName(CssClasses.CLASS_RL_PREVIEW);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        removeAll();
        String id = event.getLocation().getQueryParameters().getParameters()
                .getOrDefault("case", List.of("")).get(0);
        ResponsiveLayoutCases.find(id).ifPresentOrElse(
                c -> {
                    Component content = c.factory().apply(productService);
                    add(content);
                },
                () -> add(new H3("Unknown case: " + id)));
    }
}
