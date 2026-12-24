package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;


@PageTitle("LucideIcon – Holon Demo")
@Route(value = "LucideIcon", layout = DemoMainLayout.class)
public class LucideIconDemoView extends Div {

    public LucideIconDemoView() {
        addClassName("app-view");

        var title = new H1("LucideIcon");

        var desc = new Paragraph(
                "LucideIcon provides access to the Lucide icon set. "
                + "Each value has a create() method that produces an SVG icon component.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(basicExample());
        examples.add(commonIconsExample());

        add(title, desc, examples);
    }

    private DemoExample basicExample() {
        SvgIcon icon = LucideIcon.HOME.create();

        var row = new HorizontalLayout(icon, new Span("Home icon"));
        row.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);
        row.setSpacing(true);

        return new DemoExample("Basic Usage", row, """
                SvgIcon icon = LucideIcon.HOME.create();""");
    }

    private DemoExample commonIconsExample() {
        var layout = new HorizontalLayout();
        layout.setSpacing(true);
        layout.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);

        layout.add(iconWithLabel(LucideIcon.SEARCH,       "Search"));
        layout.add(iconWithLabel(LucideIcon.COG,          "Settings"));
        layout.add(iconWithLabel(LucideIcon.TRASH,        "Delete"));
        layout.add(iconWithLabel(LucideIcon.PLUS,         "Add"));
        layout.add(iconWithLabel(LucideIcon.EDIT,         "Edit"));
        layout.add(iconWithLabel(LucideIcon.HEART,        "Favorite"));
        layout.add(iconWithLabel(LucideIcon.CHECK_CIRCLE, "Check"));
        layout.add(iconWithLabel(LucideIcon.TRIANGLE_ALERT,      "Warning"));

        return new DemoExample("Common Icons", layout, """
                LucideIcon.SEARCH.create();
                LucideIcon.COG.create();
                LucideIcon.TRASH.create();
                LucideIcon.PLUS.create();
                LucideIcon.EDIT.create();
                LucideIcon.HEART.create();
                LucideIcon.CHECK_CIRCLE.create();
                LucideIcon.TRIANGLE_ALERT.create();""");
    }

    private static Div iconWithLabel(LucideIcon icon, String label) {
        var container = new Div();
        container.addClassNames("flex-col", "items-center", "gap-xs");
        container.add(icon.create());
        var text = new Span(label);
        text.addClassName("text-xs");
        container.add(text);
        return container;
    }
}
