package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.TabSheetBuilder;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


@PageTitle("TabSheet – Holon Demo")
@Route(value = "tab-sheet", layout = DemoMainLayout.class)
public class TabSheetDemoView extends Div {

    public TabSheetDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("TabSheet");

        var desc = new Paragraph(
                "TabSheetBuilder provides a fluent API for Vaadin TabSheet — "
                + "a component that pairs tabs with content panels, showing one at a time.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(basicExample());
        examples.add(withIconsExample());

        add(title, desc, examples);
    }

    private DemoExample basicExample() {
        var tabSheet = TabSheetBuilder.create()
                .withTab("Overview", new Span("This is the overview content."))
                .withTab("Details", new Span("Here are the details."))
                .withTab("Settings", new Span("Settings go here."))
                .build();

        return new DemoExample("Basic TabSheet", tabSheet, """
                TabSheetBuilder.create()
                    .withTab("Overview", new Span("Overview content"))
                    .withTab("Details", new Span("Details content"))
                    .withTab("Settings", new Span("Settings content"))
                    .build();""");
    }

    private DemoExample withIconsExample() {
        var tabSheet = TabSheetBuilder.create()
                .withTab(LucideIcon.HOME.create(), "Home",
                        new Span("Home tab content"))
                .withTab(LucideIcon.USER.create(), "Profile",
                        new Span("Profile tab content"))
                .withTab(LucideIcon.COG.create(), "Settings",
                        new Span("Settings tab content"))
                .build();

        return new DemoExample("With Icons", tabSheet, """
                TabSheetBuilder.create()
                    .withTab(LucideIcon.HOME.create(), "Home", content)
                    .withTab(LucideIcon.USER.create(), "Profile", content)
                    .withTab(LucideIcon.COG.create(), "Settings", content)
                    .build();""");
    }
}
