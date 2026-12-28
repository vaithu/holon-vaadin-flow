package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


@PageTitle("Vaadin Layouts – Holon Demo")
@Route(value = "vaadin-layouts", layout = DemoMainLayout.class)
public class VaadinLayoutsDemoView extends Div {

    public VaadinLayoutsDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Vaadin Layouts");

        var desc = new Paragraph(
                "The unified LayoutBuilder creates horizontal and vertical flex layouts with consistent spacing.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(horizontalExample());
        examples.add(verticalExample());

        add(title, desc, examples);
    }

    private DemoExample horizontalExample() {
        var layout = LayoutBuilder.create()
                .horizontal()
                .spacing()
                .add(colorBox("Left"), colorBox("Center"), colorBox("Right"))
                .build();

        return new DemoExample("Horizontal Layout", layout, """
                LayoutBuilder.create()
                    .horizontal()
                    .spacing()
                    .add(left, center, right)
                    .build();""");
    }

    private DemoExample verticalExample() {
        var layout = LayoutBuilder.create()
                .vertical()
                .spacing()
                .add(colorBox("Top"), colorBox("Middle"), colorBox("Bottom"))
                .build();

        return new DemoExample("Vertical Layout", layout, """
                LayoutBuilder.create()
                    .vertical()
                    .spacing()
                    .add(top, middle, bottom)
                    .build();""");
    }

    private static Span colorBox(String text) {
        var span = new Span(text);
        span.getStyle().set("padding", "var(--space-s) var(--space-m)");
        span.getStyle().set("border-radius", "var(--radius-s)");
        return span;
    }
}
