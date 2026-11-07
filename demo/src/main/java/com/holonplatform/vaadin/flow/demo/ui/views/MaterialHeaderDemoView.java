package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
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
                        + "details, tags, trailing actions and an overflow menu.");
        var examples = Responsive.flex().column().gapL().build();

        examples.add(smallExample());
        examples.add(mediumExample());
        examples.add(largeExample());
        examples.add(onDesktopOnMobileExample());
        examples.add(iconButtonsExample());

        add(title, description, examples);
    }

    private DemoExample smallExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.SMALL)
                .headline("Products")
                .trailing(new Button("New product"))
                .build();

        return new DemoExample("Small header", wrap(header), """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.SMALL)
                        .headline("Products")
                        .trailing(new Button("New product"))
                        .build();
                """);
    }

    private DemoExample mediumExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.MEDIUM)
                .viewMode(ViewModeContext.getCurrent())
                .breadcrumb(new Span("Workspace / Products"))
                .headline("Sensor catalogue")
                .subtitle(new Span("128 active items"))
                .trailing(new Button("Share"), new Button("Archive"),new Button("Edit"))
                .build();

        return new DemoExample("Medium header: trailing buttons become a menu on mobile", wrap(header), """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.MEDIUM)
                        .viewMode(ViewModeContext.getCurrent())
                        .breadcrumb(new Span("Workspace / Products"))
                        .headline("Sensor catalogue")
                        .subtitle(new Span("128 active items"))
                        .trailing(new Button("Share"), new Button("Archive"), new Button("Edit"))
                        .build();

                // desktop (or no mode): the buttons render as they are
                // mobile: two or more buttons collapse into the overflow menu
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
                .trailing(new Button("Approve"))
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
                        .trailing(new Button("Approve"))
                        .overflowAction("Delete", this::deleteProject)
                        .build();
                """);
    }

    private DemoExample iconButtonsExample() {
        var desktop = iconHeader(ViewMode.DESKTOP);
        var mobile = iconHeader(ViewMode.MOBILE);

        var preview = new Div(
                caption("Desktop mode: buttons keep their icons and render as they are"), desktop,
                caption("Mobile mode: the same trailing(...) call becomes a menu, icons kept"), mobile);
        preview.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)")
                .set("grid-template-columns", "minmax(0, 1fr)");

        return new DemoExample("Icon buttons: desktop vs mobile", preview, """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.SMALL)
                        .viewMode(mode) // ViewMode.DESKTOP or ViewMode.MOBILE
                        .headline("Invoices")
                        .trailing(
                                new Button("Export", VaadinIcon.DOWNLOAD_ALT.create()),
                                new Button("Share", VaadinIcon.SHARE.create()),
                                new Button("Edit", VaadinIcon.EDIT.create()))
                        .build();

                // desktop: three buttons with icons
                // mobile : one overflow menu with three rows (icon + label)
                """);
    }

    private static MaterialHeader iconHeader(ViewMode mode) {
        return Components.materialHeader()
                .variant(MaterialHeader.Variant.SMALL)
                .viewMode(mode)
                .headline("Invoices")
                .trailing(
                        new Button("Export", VaadinIcon.DOWNLOAD_ALT.create(),
                                e -> Notification.show("Export requested")),
                        new Button("Share", VaadinIcon.SHARE.create(),
                                e -> Notification.show("Share requested")),
                        new Button("Edit", VaadinIcon.EDIT.create(),
                                e -> Notification.show("Edit requested")))
                .build();
    }

    private static Span caption(String text) {
        var span = new Span(text);
        span.getStyle().set("font-size", "var(--lumo-font-size-s)").set("color", "var(--lumo-secondary-text-color)");
        return span;
    }

    private DemoExample onDesktopOnMobileExample() {
        var current = onDesktopOnMobileHeader("Follows the device: desktop button on desktop, menu on mobile",
                ViewModeContext.getCurrent());
        var noMode = onDesktopOnMobileHeader("No mode set: both are added (by design)", null);

        var preview = new Div(current, noMode);
        preview.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)")
                .set("grid-template-columns", "minmax(0, 1fr)");

        return new DemoExample("onDesktop / onMobile", preview, """
                Components.materialHeader()
                        .viewMode(ViewModeContext.getCurrent()) // optional
                        .headline("Users")
                        .onDesktop(h -> h.trailing(new Button("Invite user (desktop)")))
                        .onMobile(h -> h.overflowAction("Invite user", () -> Notification.show("Invite user")))
                        .build();

                // mode = current device -> desktop shows onDesktop only, mobile shows onMobile only
                // no mode set           -> both lambdas run
                """);
    }

    private static MaterialHeader onDesktopOnMobileHeader(String headline, ViewMode mode) {
        var builder = Components.materialHeader().variant(MaterialHeader.Variant.SMALL);
        if (mode != null) {
            builder.viewMode(mode);
        }
        return builder.headline(headline)
                .onDesktop(h -> h.trailing(new Button("Invite user (desktop)")))
                .onMobile(h -> h.overflowAction("Invite user (mobile)", () -> Notification.show("Invite user")))
                .build();
    }

    private static Div wrap(MaterialHeader header) {
        return new Div(header);
    }
}
