package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Demo page for the Material 3 {@link MaterialHeader} component. */
@PageTitle("Material Header - Holon Demo")
@Route(value = "material-header", layout = DemoMainLayout.class)
public class MaterialHeaderDemoView extends Div {

    private static final String EXPORT = "Export";

    public MaterialHeaderDemoView() {
        addClassName("app-view");

        var title = new H1("Material Header");
        var description = new Paragraph(
                "Material 3 content header with explicit breadcrumb, media, headline, subtitle, "
                        + "details, tags, and primary/secondary action slots.");
        var examples = ResponsiveDiv.flex().column().gapL().build();

        examples.add(smallExample());
        examples.add(mediumExample());
        examples.add(largeExample());
        examples.add(modeAwareExample());
        examples.add(onDesktopOnMobileExample());

        add(title, description, examples);
    }

    private DemoExample smallExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.SMALL)
                .headline("Products")
                .primaryAction(new Button("New product"))
                .build();

        return new DemoExample("Small header", wrap(header), """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.SMALL)
                        .headline("Products")
                        .primaryAction(new Button("New product"))
                        .build();
                """);
    }

    private DemoExample mediumExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.MEDIUM)
                .breadcrumb(new Span("Workspace / Products"))
                .headline("Sensor catalogue")
                .subtitle(new Span("128 active items"))
                .secondaryAction(new Button("Share"), new Button("Archive"))
                .primaryAction(new Button("Edit"))
                .build();

        return new DemoExample("Medium header with breadcrumb", wrap(header), """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.MEDIUM)
                        .breadcrumb(new Span("Workspace / Products"))
                        .headline("Sensor catalogue")
                        .subtitle(new Span("128 active items"))
                        .secondaryAction(new Button("Share"), new Button("Archive"))
                        .primaryAction(new Button("Edit"))
                        .build();
                """);
    }

    private DemoExample largeExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.LARGE)
                .breadcrumb(new Span("Workspace / Products / Phoenix"))
                .media(new Avatar("Project Phoenix"))
                .headline("Project Phoenix")
                .subtitle(new Span("Q3 launch dossier"))
                .details(
                        new Span("Owner: Sara Parker"),
                        new Span("Due in 3 days"),
                        new Span("Status: In review"))
                .tags(new Span("Priority"), new Span("High"), new Span("Design"))
                .secondaryAction(new Button("Share"), new Button("Archive"))
                .primaryAction(new Button("Approve"))
                .overflowAction("Delete", () -> Notification.show("Delete requested"))
                .build();

        return new DemoExample("Large header with media, details, and tags", wrap(header), """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.LARGE)
                        .breadcrumb(new Span("Workspace / Products / Phoenix"))
                        .media(new Avatar("Project Phoenix"))
                        .headline("Project Phoenix")
                        .subtitle(new Span("Q3 launch dossier"))
                        .details(
                                new Span("Owner: Sara Parker"),
                                new Span("Due in 3 days"),
                                new Span("Status: In review"))
                        .tags(new Span("Priority"), new Span("High"), new Span("Design"))
                        .secondaryAction(new Button("Share"), new Button("Archive"))
                        .primaryAction(new Button("Approve"))
                        .overflowAction("Delete", this::deleteProject)
                        .build();
                """);
    }

    private DemoExample modeAwareExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.LARGE)
                .viewMode(ViewMode.MOBILE)
                .breadcrumb(new Span("Workspace / Products / Phoenix"))
                .headline("Project Phoenix")
                .subtitle(new Span("Q3 launch dossier"))
                .primaryAction(new Button("Approve"))
                .responsiveAction(new Button(EXPORT, e -> Notification.show("Export requested")))
                .responsiveAction(new Button("Review", e -> Notification.show("Review requested")))
                .build();

        var toggle = new Button("Switch to desktop mode", VaadinIcon.ARROWS_LONG_RIGHT.create());
        toggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        toggle.addClickListener(event -> {
            var next = header.getViewMode() == ViewMode.MOBILE ? ViewMode.DESKTOP : ViewMode.MOBILE;
            header.setViewMode(next);
            toggle.setText(next == ViewMode.MOBILE ? "Switch to desktop mode" : "Switch to mobile mode");
        });

        var preview = new Div(header, toggle);
        preview.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)");

        return new DemoExample("ViewMode-driven responsiveness", preview, """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.LARGE)
                        .viewMode(ViewMode.MOBILE)
                        .breadcrumb(new Span("Workspace / Products / Phoenix"))
                        .headline("Project Phoenix")
                        .subtitle(new Span("Q3 launch dossier"))
                        .primaryAction(new Button("Approve"))
                        .responsiveAction(new Button("Export", e -> export()))
                        .responsiveAction(new Button("Review", e -> review()))
                        .build();

                header.setViewMode(header.getViewMode() == ViewMode.MOBILE
                        ? ViewMode.DESKTOP
                        : ViewMode.MOBILE);
                """);
    }

    private DemoExample onDesktopOnMobileExample() {
        var noMode = onDesktopOnMobileHeader("No mode set: both are added", null);
        var desktop = onDesktopOnMobileHeader("DESKTOP: only onDesktop runs", ViewMode.DESKTOP);
        var mobile = onDesktopOnMobileHeader("MOBILE: only onMobile runs", ViewMode.MOBILE);
        var current = onDesktopOnMobileHeader("getCurrent(): follows the device",
                ViewModeContext.getCurrent());

        var preview = new Div(noMode, desktop, mobile, current);
        preview.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)")
                .set("grid-template-columns", "minmax(0, 1fr)");

        return new DemoExample("onDesktop / onMobile", preview, """
                Components.materialHeader()
                        .viewMode(ViewModeContext.getCurrent()) // optional
                        .headline("Users")
                        .onDesktop(h -> h.primaryAction(new Button("Invite user (desktop)")))
                        .onMobile(h -> h.responsiveAction(new Button("Invite user (mobile)")))
                        .build();

                // no mode      -> both lambdas run
                // DESKTOP      -> only onDesktop runs
                // MOBILE       -> only onMobile runs
                """);
    }

    private static MaterialHeader onDesktopOnMobileHeader(String headline, ViewMode mode) {
        var builder = Components.materialHeader().variant(MaterialHeader.Variant.SMALL);
        if (mode != null) {
            builder.viewMode(mode);
        }
        return builder.headline(headline)
                .onDesktop(h -> h.primaryAction(new Button("Invite user (desktop)")))
                .onMobile(h -> h.responsiveAction(new Button("Invite user (mobile)")))
                .build();
    }

    private static Div wrap(MaterialHeader header) {
        return new Div(header);
    }
}
