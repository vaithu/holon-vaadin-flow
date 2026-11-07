package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.MaterialAppBar;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.enums.MaterialAppBarVariant;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Demo for {@link ViewModeContext} — the per-UI {@link ViewMode} signal computed from the browser's
 * window-size and screen-orientation signals — showing two independent components,
 * {@link MaterialAppBar} and {@link MaterialHeader}, that read the same context without being wired
 * to each other.
 *
 * <p>Both components expose a plain {@code setViewMode(ViewMode)} setter and explicitly document
 * that they "do not inspect browser dimensions" themselves — they expect the application to feed
 * the mode in from its own responsive infrastructure. {@link ViewModeContext} is exactly that
 * infrastructure: resize the browser window once and every subscribed component updates, with no
 * manual toggle button and no direct reference between the components.
 */
@PageTitle("ViewModeContext - Holon Demo")
@Route(value = "viewmode-context", layout = DemoMainLayout.class)
public class ViewModeContextDemoView extends Div {

    public ViewModeContextDemoView() {
        addClassName("app-view");

        var title = new H1("ViewModeContext");
        var description = new Paragraph(
                "ViewModeContext exposes the current ViewMode as a per-UI computed Signal, derived "
                        + "from the browser's window-size and screen-orientation signals. Any component, "
                        + "anywhere in the app, can read it — once (a snapshot) or reactively "
                        + "(auto-updating). Because it is computed, it notifies only when the mode really "
                        + "changes, not on every resize event. The examples below drive MaterialAppBar and "
                        + "MaterialHeader from it: resize the browser window and watch both react, with no "
                        + "button and no direct link between them.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(oneOffSnapshotExample());
        examples.add(liveAppBarExample());
        examples.add(liveHeaderExample());
        examples.add(sharedContextExample());

        add(title, description, examples);
    }

    // ── Example 1 ────────────────────────────────────────────────────────────

    /**
     * A plain, non-reactive snapshot: {@code getCurrent()} is read once, at build time, to pick
     * the initial variant. It will not update again if the window is later resized.
     */
    private DemoExample oneOffSnapshotExample() {
        // isMobile(), not "== ViewMode.MOBILE": the tracker reports the posture-aware constants
        // MOBILE_PORTRAIT / MOBILE_LANDSCAPE, so an identity check against MOBILE never matches.
        ViewMode initialMode = ViewModeContext.getCurrent();

        var header = Components.materialHeader()
                .variant(initialMode.isMobile() ? MaterialHeader.Variant.SMALL : MaterialHeader.Variant.MEDIUM)
                .headline("Account")
                .subtitle(new Span("Variant chosen once from ViewModeContext.getCurrent()"))
                .trailing(new Button("Edit"))
                .build();

        return new DemoExample("One-off read — ViewModeContext.getCurrent()", wrap(header), """
                // A plain snapshot: read once, no further updates even if the window is resized.
                // Safe from a constructor — the signal is derived from the UI, so it is available
                // as soon as there is one, and falls back to DESKTOP when there is not.
                ViewMode initialMode = ViewModeContext.getCurrent();

                MaterialHeader header = Components.materialHeader()
                        .variant(initialMode.isMobile()
                                ? MaterialHeader.Variant.SMALL
                                : MaterialHeader.Variant.MEDIUM)
                        .headline("Account")
                        .trailing(new Button("Edit"))
                        .build();
                """);
    }

    // ── Example 2 ────────────────────────────────────────────────────────────

    /**
     * Reactive read: a {@code Signal.effect} keeps {@code MaterialAppBar.setViewMode(...)} in sync
     * with {@link ViewModeContext#getSignal()} for as long as the app bar is attached.
     */
    private DemoExample liveAppBarExample() {
        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.SMALL)
                .headline("Inbox")
                .leading(action(VaadinIcon.MENU, "Open navigation"))
                .actions(action(VaadinIcon.PLUS, "Create item"))
                .responsiveAction(new Button("Filter"), "Filter", () -> { })
                .responsiveAction(new Button("Sort"), "Sort", () -> { })
                .build();

        var modeLabel = new Span();
        appBar.addAttachListener(event -> {
            ViewModeContext.bind(appBar, appBar::setViewMode);
            modeLabel.getElement().bindText(
                    ViewModeContext.getSignal(event.getUI()).map(mode -> "Current ViewMode: " + mode));
        });

        var hint = new Paragraph(
                "Resize the browser window: no button, no manual wiring — the label and the app "
                        + "bar's collapsed actions both update from the same ViewModeContext signal.");

        var preview = new Div(modeLabel, appBar, hint);
        preview.getStyle().set("display", "grid").set("gap", "var(--lumo-space-m)");

        return new DemoExample("Live-resize app bar — ViewModeContext.bind()", preview, """
                MaterialAppBar appBar = Components.materialAppBar()
                        .variant(MaterialAppBar.Variant.SMALL)
                        .headline("Inbox")
                        .leading(new Button(VaadinIcon.MENU.create()))
                        .actions(new Button(VaadinIcon.PLUS.create()))
                        .responsiveAction(new Button("Filter"), "Filter", () -> {})
                        .responsiveAction(new Button("Sort"), "Sort", () -> {})
                        .build();

                // One line. bind() creates a component-scoped effect, so it is dormant while the
                // component is detached, disposed with it, and — because the underlying signal is
                // computed — fires only when the mode genuinely changes, not on every resize event.
                ViewModeContext.bind(appBar, appBar::setViewMode);
                """);
    }

    // ── Example 3 ────────────────────────────────────────────────────────────

    /**
     * Same reactive pattern applied to {@link MaterialHeader}.
     */
    private DemoExample liveHeaderExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.MEDIUM)
                .headline("Sensor catalogue")
                .subtitle(new Span("128 active items"))
                .trailing(new Button("Share"))
                .build();

        header.addAttachListener(event -> ViewModeContext.bind(header, header::setViewMode));

        return new DemoExample("Live-resize header — ViewModeContext.bind()", wrap(header), """
                MaterialHeader header = Components.materialHeader()
                        .variant(MaterialHeader.Variant.MEDIUM)
                        .headline("Sensor catalogue")
                        .subtitle(new Span("128 active items"))
                        .trailing(new Button("Share"), new Button("Edit"))
                        .build();

                ViewModeContext.bind(header, header::setViewMode);
                """);
    }

    // ── Example 4 ────────────────────────────────────────────────────────────

    /**
     * Two components, wired independently, that stay in sync purely because both read the same
     * session-scoped {@link ViewModeContext} signal — no reference between them.
     */
    private DemoExample sharedContextExample() {
        var header = Components.materialHeader()
                .variant(MaterialHeader.Variant.SMALL)
                .headline("Team members")
                .trailing(new Button("Invite"))
                .build();

        var appBar = Components.materialAppBar()
                .variant(MaterialAppBarVariant.SMALL)
                .headline("Team members")
                .leading(action(VaadinIcon.MENU, "Open navigation"))
                .responsiveAction(new Button("Filter"), "Filter", () -> { })
                .build();

        ViewModeContext.bind(header, header::setViewMode);
        ViewModeContext.bind(appBar, appBar::setViewMode);

        var wrapper = Responsive.flex().column().gapM().build();
        wrapper.add(new Span("MaterialHeader"), header, new Span("MaterialAppBar"), appBar);

        return new DemoExample("Single source of truth — two unrelated components", wrapper, """
                // Neither component references the other; both simply read the same per-UI signal.
                // Resize the browser once and watch both update.
                ViewModeContext.bind(header, header::setViewMode);
                ViewModeContext.bind(appBar, appBar::setViewMode);
                """);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────


    private static Button action(VaadinIcon icon, String label) {
        var button = new Button(icon.create());
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ICON);
        button.setAriaLabel(label);
        return button;
    }

    private static Div wrap(Component component) {
        return new Div(component);
    }
}
