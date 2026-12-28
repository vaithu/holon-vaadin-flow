package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.MaterialAppBar;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.enums.MaterialAppBarColor;
import com.iyensoft.vaadin.flow.enums.MaterialAppBarVariant;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Demo page for the Material 3 {@link MaterialAppBar} component. */
@PageTitle("Material AppBar - Holon Demo")
@Route(value = "material-app-bar", layout = DemoMainLayout.class)
public class MaterialAppBarDemoView extends Div {

    public MaterialAppBarDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Material AppBar");
        var description = new Paragraph(
                "Material 3 app bar variants with explicit leading, headline, subtitle, "
                        + "trailing action, search, alignment, and scroll-state configuration.");
        var examples = Responsive.flex().column().gapL().build();

        examples.add(smallExample());
        examples.add(searchExample());
        examples.add(modeAwareExample());
        examples.add(mediumFlexibleExample());
        examples.add(largeFlexibleExample());
        examples.add(colorVariantsExample());

        add(title, description, examples);
    }

    private DemoExample smallExample() {
        var menu = action(LucideIcon.MENU, "Open navigation");
        var settings = action(LucideIcon.COG, "Open settings");
        var appBar = Components.materialAppBar()
                .headline("Dashboard")
                .leading(menu)
                .actions(settings)
                .build();

        return new DemoExample("Small app bar", wrap(appBar), """
                MaterialAppBar appBar = Components.materialAppBar()
                        .headline("Dashboard")
                        .leading(new Button(LucideIcon.MENU.create()))
                        .actions(new Button(LucideIcon.COG.create()))
                        .build();
                """);
    }

    private DemoExample searchExample() {
        var search = new TextField();
        search.setPlaceholder("Search");
        search.setPrefixComponent(LucideIcon.SEARCH.create());

        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.SEARCH)
                .search()
                .leading(action(LucideIcon.ARROW_LEFT, "Close search"))
                .headline(search)
                .actions(action(LucideIcon.MIC, "Use voice search"))
                .responsiveAction(action(LucideIcon.FILTER, "Filter"), "Filter", () -> { })
                .responsiveAction(action(LucideIcon.ARROW_UP_DOWN, "Sort"), "Sort", () -> { })
                .build();

        return new DemoExample("Search app bar", wrap(appBar), """
                TextField search = new TextField();
                search.setPlaceholder("Search");
                search.setPrefixComponent(LucideIcon.SEARCH.create());

                MaterialAppBar appBar = Components.materialAppBar()
                        .variant(MaterialAppBarVariant.SEARCH)
                        .search()
                        .leading(new Button(LucideIcon.ARROW_LEFT.create()))
                        .headline(search)
                        .actions(new Button(LucideIcon.MIC.create()))
                        .responsiveAction(new Button(LucideIcon.FILTER.create()), "Filter", this::openFilters)
                        .responsiveAction(new Button(LucideIcon.ARROW_UP_DOWN.create()), "Sort", this::openSort)
                        .build();
                """);
    }

    private DemoExample modeAwareExample() {
        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.SMALL)
                .viewMode(ViewMode.MOBILE)
                .headline("Inbox")
                .leading(action(LucideIcon.MENU, "Open navigation"))
                .actions(action(LucideIcon.PLUS, "Create item"))
                .responsiveAction(new Button("Filter"), "Filter", () -> { })
                .responsiveAction(new Button("Sort"), "Sort", () -> { })
                .build();

        var toggle = new Button("Switch to desktop mode", LucideIcon.MOVE_RIGHT.create());
        toggle.addThemeVariants(ButtonVariant.TERTIARY);
        toggle.addClickListener(event -> appBar.setViewMode(
                appBar.getViewMode() == ViewMode.MOBILE ? ViewMode.DESKTOP : ViewMode.MOBILE));

        var preview = new Div(appBar, toggle);
        preview.getStyle().set("display", "grid").set("gap", "var(--app-space-m)");

        return new DemoExample("ViewMode-driven responsiveness", preview, """
                MaterialAppBar appBar = Components.materialAppBar()
                        .variant(MaterialAppBarVariant.SMALL)
                        .viewMode(ViewMode.MOBILE)
                        .headline("Inbox")
                        .leading(new Button(LucideIcon.MENU.create()))
                        .actions(new Button(LucideIcon.PLUS.create()))
                        .responsiveAction(new Button("Filter"), "Filter", () -> {})
                        .responsiveAction(new Button("Sort"), "Sort", () -> {})
                        .build();

                appBar.setViewMode(appBar.getViewMode() == ViewMode.MOBILE
                        ? ViewMode.DESKTOP
                        : ViewMode.MOBILE);
                """);
    }

    private DemoExample mediumFlexibleExample() {
        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.MEDIUM_FLEXIBLE)
                .headline("Orders")
                .subtitle(new Span("12 open orders"))
                .leading(action(LucideIcon.ARROW_LEFT, "Go back"))
                .actions(action(LucideIcon.ELLIPSIS, "More actions"))
                .build();

        return new DemoExample("Medium flexible app bar", wrap(appBar), """
                MaterialAppBar appBar = Components.materialAppBar()
                        .variant(MaterialAppBarVariant.MEDIUM_FLEXIBLE)
                        .headline("Orders")
                        .subtitle(new Span("12 open orders"))
                        .leading(new Button(LucideIcon.ARROW_LEFT.create()))
                        .actions(new Button(LucideIcon.ELLIPSIS.create()))
                        .build();
                """);
    }

    private DemoExample largeFlexibleExample() {
        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.LARGE_FLEXIBLE)
                .headline("Account")
                .subtitle(new Span("Personal preferences"))
                .leading(new Avatar("Jane Doe"))
                .actions(action(LucideIcon.EDIT, "Edit account"))
                .centered()
                .scrolled()
                .build();

        var toggle = new Button("Toggle scroll state", LucideIcon.ARROW_DOWN.create());
        toggle.addThemeVariants(ButtonVariant.TERTIARY);
        toggle.addClickListener(event -> {
            boolean scrolled = appBar.getClassNames().contains(CssClasses.CLASS_MATERIAL_APP_BAR_SCROLLED);
            appBar.setScrolled(!scrolled);
        });

        var preview = new Div(appBar, toggle);
        preview.getStyle().set("display", "grid").set("gap", "var(--app-space-m)");

        return new DemoExample("Large flexible, centered, and scrolled", preview, """
                MaterialAppBar appBar = Components.materialAppBar()
                        .variant(MaterialAppBarVariant.LARGE_FLEXIBLE)
                        .headline("Account")
                        .subtitle(new Span("Personal preferences"))
                        .leading(new Avatar("Jane Doe"))
                        .actions(new Button(LucideIcon.EDIT.create()))
                        .centered()
                        .scrolled()
                        .build();
                """);
    }

    private static Button action(LucideIcon icon, String label) {
        var button = new Button(icon.create());
        button.addThemeVariants(ButtonVariant.TERTIARY);
        button.setAriaLabel(label);
        return button;
    }

    private DemoExample colorVariantsExample() {
        var indigo = Components.materialAppBar()
                .headline("Projects")
                .color(MaterialAppBarColor.INDIGO)
                .leading(action(LucideIcon.MENU, "Open navigation"))
                .actions(action(LucideIcon.SEARCH, "Search"), action(LucideIcon.ELLIPSIS, "More actions"))
                .build();

        var teal = Components.materialAppBar()
                .headline("Analytics")
                .color(MaterialAppBarColor.TEAL)
                .leading(action(LucideIcon.ARROW_LEFT, "Go back"))
                .actions(action(LucideIcon.REFRESH_CW, "Refresh"), action(LucideIcon.ELLIPSIS, "More actions"))
                .build();

        var gradient = Components.materialAppBar()
                .headline("StaffOS")
                .color(MaterialAppBarColor.GRADIENT)
                .leading(action(LucideIcon.MENU, "Open navigation"))
                .actions(action(LucideIcon.SEARCH, "Search"), action(LucideIcon.BELL, "Notifications"))
                .build();

        var preview = Responsive.flex().column().gapM().build();
        preview.add(indigo, teal, gradient);

        return new DemoExample("Color variants", preview, """
                MaterialAppBar indigo = Components.materialAppBar()
                        .headline("Projects")
                        .color(MaterialAppBarColor.INDIGO)
                        .leading(new Button(LucideIcon.MENU.create()))
                        .actions(new Button(LucideIcon.SEARCH.create()),
                                 new Button(LucideIcon.ELLIPSIS.create()))
                        .build();

                // Also available: TEAL, EMERALD, ORANGE, ROSE, PURPLE, SLATE, GRADIENT
                MaterialAppBar gradient = Components.materialAppBar()
                        .headline("StaffOS")
                        .color(MaterialAppBarColor.GRADIENT)
                        .build();
                """);
    }

    private static Div wrap(MaterialAppBar appBar) {
        return new Div(appBar);
    }
}
