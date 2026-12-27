package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.Fab;
import com.iyensoft.vaadin.flow.components.FabMenu;
import com.iyensoft.vaadin.flow.components.FabMenuItem;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Demo page for the {@link Fab} component — a Material Design 3
 * <a href="https://m3.material.io/components/floating-action-button/overview">Floating Action Button</a>.
 *
 * <p>Covers:
 * <ol>
 *   <li>All color schemes (SURFACE, PRIMARY, SECONDARY, TERTIARY)</li>
 *   <li>All size presets (SMALL, DEFAULT, LARGE)</li>
 *   <li>Extended FAB with a text label, collapsible back to icon-only</li>
 *   <li>Lowered (reduced elevation) variant</li>
 *   <li>Fluent builder API usage</li>
 *   <li>Fixed on-screen docking positions</li>
 *   <li>{@link FabMenu} — a "speed-dial" menu of related actions</li>
 * </ol>
 */
@PageTitle("Fab – Holon Demo")
@Route(value = "fab", layout = DemoMainLayout.class)
public class FabDemoView extends Div {

    public FabDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Fab");

        var desc = new Paragraph(
                "Material Design 3 Floating Action Button — represents the primary, most important, " +
                "or most common action on a screen. Comes in three sizes and four color schemes, and " +
                "can be extended to show a text label next to the icon.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(colorsExample());
        examples.add(sizesExample());
        examples.add(extendedExample());
        examples.add(loweredExample());
        examples.add(builderExample());
        examples.add(positionExample());
        examples.add(menuExample());

        add(title, desc, examples);
    }

    // ── Example builders ────────────────────────────────────────────────────

    private DemoExample colorsExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW, CssClasses.CLASS_DEMO_STACK_ALIGN_CENTER);

        row.add(Fab.builder(LucideIcon.PLUS, Fab.Color.SURFACE).build());
        row.add(Fab.builder(LucideIcon.EDIT, Fab.Color.PRIMARY).build());
        row.add(Fab.builder(LucideIcon.STAR, Fab.Color.SECONDARY).build());
        row.add(Fab.builder(LucideIcon.HEART, Fab.Color.TERTIARY).build());

        return new DemoExample("Color Schemes", row, """
                // Surface (default, low emphasis)
                Fab.builder(LucideIcon.PLUS, Fab.Color.SURFACE).build();

                // Primary — the most prominent action
                Fab.builder(LucideIcon.EDIT, Fab.Color.PRIMARY).build();

                // Secondary
                Fab.builder(LucideIcon.STAR, Fab.Color.SECONDARY).build();

                // Tertiary — for visual variety
                Fab.builder(LucideIcon.HEART, Fab.Color.TERTIARY).build();
                """);
    }

    private DemoExample sizesExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW, CssClasses.CLASS_DEMO_STACK_ALIGN_CENTER);

        row.add(Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).size(Fab.Size.SMALL).build());
        row.add(Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).size(Fab.Size.DEFAULT).build());
        row.add(Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).size(Fab.Size.LARGE).build());

        return new DemoExample("Size Presets", row, """
                // Small — 40dp container / 24dp icon
                Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).size(Fab.Size.SMALL).build();

                // Default — 56dp container / 24dp icon
                Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).size(Fab.Size.DEFAULT).build();

                // Large — 96dp container / 36dp icon
                Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).size(Fab.Size.LARGE).build();
                """);
    }

    private DemoExample extendedExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW, CssClasses.CLASS_DEMO_STACK_ALIGN_CENTER);

        var compose = Fab.builder(LucideIcon.EDIT, Fab.Color.PRIMARY).extended("Compose").build();
        var collapsed = Fab.builder(LucideIcon.PLUS, Fab.Color.SECONDARY).extended("New item").build();
        collapsed.collapse();

        row.add(compose);
        row.add(collapsed);
        row.add(new Paragraph("(second FAB was extended then collapsed back to icon-only)"));

        return new DemoExample("Extended FAB", row, """
                // Extended — pill shape with icon + label
                Fab compose = Fab.builder(LucideIcon.EDIT, Fab.Color.PRIMARY)
                    .extended("Compose")
                    .build();

                // Collapse back to icon-only at runtime (e.g. on scroll)
                Fab fab = Fab.builder(LucideIcon.PLUS, Fab.Color.SECONDARY).extended("New item").build();
                fab.collapse();
                """);
    }

    private DemoExample loweredExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW, CssClasses.CLASS_DEMO_STACK_ALIGN_CENTER);

        row.add(Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).build());
        row.add(Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).lowered().build());

        return new DemoExample("Lowered (reduced elevation)", row, """
                // Standard elevation
                Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).build();

                // Lowered — for FABs overlapping other elevated surfaces (e.g. bottom app bar)
                Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY).lowered().build();
                """);
    }

    private DemoExample builderExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW, CssClasses.CLASS_DEMO_STACK_ALIGN_CENTER);

        row.add(Fab.builder().build());
        row.add(Fab.builder(LucideIcon.CHECK).build());
        row.add(Fab.builder(LucideIcon.TRASH, Fab.Color.TERTIARY).size(Fab.Size.LARGE).build());

        return new DemoExample("Builder API", row, """
                // Bare — LucideIcon.PLUS, surface color, default size
                Fab.builder().build();

                // Icon only
                Fab.builder(LucideIcon.CHECK).build();

                // Full chain
                Fab.builder(LucideIcon.TRASH, Fab.Color.TERTIARY)
                    .size(Fab.Size.LARGE)
                    .onClick(e -> confirmDelete())
                    .build();
                """);
    }

    private DemoExample positionExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW);
        row.add(new Paragraph(
                "Fab.Position docks the FAB with position:fixed and a 16dp margin from the " +
                "screen edge — M3 recommends a single, consistently placed FAB per screen."));

        return new DemoExample("Fixed Position (bottom-end)", row, """
                Fab fab = Fab.builder(LucideIcon.PLUS, Fab.Color.PRIMARY)
                    .position(Fab.Position.BOTTOM_END)
                    .onClick(e -> createNewItem())
                    .build();
                """);
    }

    private DemoExample menuExample() {
        var row = new Div();
        row.addClassNames(CssClasses.CLASS_DEMO_STACK, CssClasses.CLASS_DEMO_STACK_ROW);
        row.getStyle().set("min-height", "260px").set("align-items", "flex-end");

        var menu = FabMenu.builder(LucideIcon.PLUS, Fab.Color.PRIMARY)
                .item(LucideIcon.EDIT, "Compose", e -> UIUtils.showNotification("Compose selected"))
                .item(LucideIcon.CAMERA, "Photo", Fab.Color.TERTIARY, e -> UIUtils.showNotification("Photo selected"))
                .item(LucideIcon.UPLOAD, "Attach", e -> UIUtils.showNotification("Attach selected"))
                .item(FabMenuItem.of(LucideIcon.TRASH, "Unavailable", e -> {}).enabled(false))
                .build();

        row.add(menu);
        row.add(new Paragraph(
                "Tap the primary FAB to reveal the stacked actions (each closes the menu on " +
                "selection); tap the scrim or the FAB again to close without choosing."));

        return new DemoExample("FAB Menu (speed-dial)", row, """
                FabMenu menu = FabMenu.builder(LucideIcon.PLUS, Fab.Color.PRIMARY)
                    .position(Fab.Position.BOTTOM_END)   // dock to a screen corner in real usage
                    .item(LucideIcon.EDIT, "Compose", e -> compose())
                    .item(LucideIcon.CAMERA, "Photo", Fab.Color.TERTIARY, e -> takePhoto())
                    .item(LucideIcon.UPLOAD, "Attach", e -> attach())
                    .build();

                // Programmatic control
                menu.open();
                menu.close();
                menu.toggle();
                menu.isOpen();

                // Disable the full-screen scrim, or add items later
                menu.setBackdrop(false);
                menu.addItem(FabMenuItem.of(LucideIcon.TRASH, "Delete", Fab.Color.SECONDARY, e -> delete()));
                """);
    }
}




