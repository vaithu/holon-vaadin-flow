package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;


@PageTitle("LucideIcon – Holon Demo")
@Route(value = "LucideIcon", layout = DemoMainLayout.class)
public class LucideIconDemoView extends Div {

    public LucideIconDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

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

        var row = LayoutBuilder.create(icon, new Span("Home icon")).horizontal()
                .alignItems(AlignItems.CENTER).gap(Gap.MEDIUM).build();

        return new DemoExample("Basic Usage", row, """
                SvgIcon icon = LucideIcon.HOME.create();""");
    }

    private DemoExample commonIconsExample() {
        var layout = LayoutBuilder.create().horizontal().alignItems(AlignItems.CENTER).gap(Gap.MEDIUM).build();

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
        container.addClassNames(CssClasses.CLASS_FLEX_COL, CssClasses.CLASS_ITEMS_CENTER, CssClasses.CLASS_GAP_XS);
        container.add(icon.create());
        var text = new Span(label);
        text.addClassName(CssClasses.CLASS_TEXT_XS);
        container.add(text);
        return container;
    }
}
