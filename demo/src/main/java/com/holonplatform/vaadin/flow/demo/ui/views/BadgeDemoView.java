package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.badge.Badge;
import com.vaadin.flow.component.badge.BadgeVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


@PageTitle("Badge – Holon Demo")
@Route(value = "badge", layout = DemoMainLayout.class)
public class BadgeDemoView extends Div {

    public BadgeDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Badge");

        var desc = new Paragraph(
                "A native Vaadin badge for compact status, count, and label indicators. "
                + "Supports success, warning, error, contrast, filled, and small variants.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(defaultExample());
        examples.add(colorsExample());
        examples.add(statusExample());
        examples.add(smallExample());

        add(title, desc, examples);
    }

    private DemoExample defaultExample() {
        var badge = new Badge("Default");

        return new DemoExample("Default Badge", badge, """
                new Badge("Default")""");
    }

    private DemoExample colorsExample() {
        var layout = LayoutBuilder.create().horizontal().gap(Gap.MEDIUM).build();
        var normal = new Badge("Normal");
        var success = new Badge("Success");
        success.addThemeVariants(BadgeVariant.SUCCESS);
        var warning = new Badge("Warning");
        warning.addThemeVariants(BadgeVariant.WARNING);
        var error = new Badge("Error");
        error.addThemeVariants(BadgeVariant.ERROR);
        var contrast = new Badge("Contrast");
        contrast.addThemeVariants(BadgeVariant.CONTRAST);
        var filled = new Badge("Filled");
        filled.addThemeVariants(BadgeVariant.FILLED);
        layout.add(normal, success, warning, error, contrast, filled);

        return new DemoExample("Color Variants", layout, """
                var normal = new Badge("Normal");
                var success = new Badge("Success");
                success.addThemeVariants(BadgeVariant.SUCCESS);
                var warning = new Badge("Warning");
                warning.addThemeVariants(BadgeVariant.WARNING);
                var error = new Badge("Error");
                error.addThemeVariants(BadgeVariant.ERROR);
                var contrast = new Badge("Contrast");
                contrast.addThemeVariants(BadgeVariant.CONTRAST);
                var filled = new Badge("Filled");
                filled.addThemeVariants(BadgeVariant.FILLED);""");
    }

    private DemoExample statusExample() {
        var layout = LayoutBuilder.create().horizontal().gap(Gap.MEDIUM).build();
        var success = new Badge("Success");
        success.addThemeVariants(BadgeVariant.SUCCESS, BadgeVariant.FILLED);
        var error = new Badge("Error");
        error.addThemeVariants(BadgeVariant.ERROR, BadgeVariant.FILLED);
        layout.add(success, error);

        return new DemoExample("Filled Status Variants", layout, """
                var success = new Badge("Success");
                success.addThemeVariants(BadgeVariant.SUCCESS, BadgeVariant.FILLED);
                var error = new Badge("Error");
                error.addThemeVariants(BadgeVariant.ERROR, BadgeVariant.FILLED);""");
    }

    private DemoExample smallExample() {
        var layout = LayoutBuilder.create().horizontal().gap(Gap.MEDIUM).build();
        var smallFilled = new Badge("Small Filled");
        smallFilled.addThemeVariants(BadgeVariant.SMALL, BadgeVariant.FILLED);
        var smallContrast = new Badge("Small Contrast");
        smallContrast.addThemeVariants(BadgeVariant.SMALL, BadgeVariant.CONTRAST);
        layout.add(smallFilled, smallContrast);

        return new DemoExample("Small Size", layout, """
                var smallFilled = new Badge("Small Filled");
                smallFilled.addThemeVariants(BadgeVariant.SMALL, BadgeVariant.FILLED);
                var smallContrast = new Badge("Small Contrast");
                smallContrast.addThemeVariants(BadgeVariant.SMALL, BadgeVariant.CONTRAST);""");
    }
}
