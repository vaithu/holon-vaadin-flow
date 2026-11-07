package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.IFrame;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Real-world responsive layouts shown side by side at phone (375px), tablet (800px) and
 * desktop (1100px) widths. Each frame is an iframe onto {@link ResponsiveLayoutsPreviewView},
 * so the breakpoints react to the frame width exactly as they would on a real device.
 */
@PageTitle("Responsive Layouts – Holon Demo")
@Route(value = "responsive-layouts", layout = DemoMainLayout.class)
@StyleSheet("context://responsive-layouts-demo.css")
public class ResponsiveLayoutsDemoView extends Div {

    private record Device(String label, int width) {
    }

    private static final Device[] DEVICES = {
            new Device("Phone · 375px", 375),
            new Device("Tablet · 800px", 800),
            new Device("Desktop · 1100px", 1100)
    };

    public ResponsiveLayoutsDemoView() {
        addClassName("app-view");

        var examples = Responsive.flex().column().gapL().build();
        for (var c : ResponsiveLayoutCases.ALL) {
            examples.add(new DemoExample(c.title(), frames(c), c.code()));
        }

        add(new H1("Responsive layouts in practice"),
                new Paragraph("Each case renders at three viewport widths. Fluid rows adapt to the space "
                        + "available; grids switch column counts and spans at the md (768px) and lg (1024px) "
                        + "breakpoints."),
                examples);
    }

    private static Component frames(ResponsiveLayoutCases.Case c) {
        var wrapper = new Div();
        wrapper.addClassName("rl-frames");
        wrapper.add(new Paragraph(c.description()));
        var row = new Div();
        row.addClassName("rl-frame-row");
        for (var device : DEVICES) {
            var frame = new IFrame("responsive-layouts-preview?case=" + c.id());
            frame.setWidth(device.width() + "px");
            frame.setHeight("460px");
            frame.addClassName("rl-frame");
            var label = new Span(device.label());
            label.addClassName("rl-frame-label");
            var cell = new Div(label, frame);
            cell.addClassName("rl-frame-cell");
            row.add(cell);
        }
        wrapper.add(row);
        return wrapper;
    }
}
