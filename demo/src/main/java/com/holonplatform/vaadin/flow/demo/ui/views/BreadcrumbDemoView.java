package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;


/**
 * Demo page for the standard Vaadin {@link Breadcrumbs} component.
 *
 * <p>Covers:
 * <ol>
 *   <li>Manual composition (explicit {@link BreadcrumbsItem}s, separators and the
 *   current-page marker are rendered automatically)</li>
 *   <li>Prefix icons on items</li>
 *   <li>Overflow collapsing for long trails (automatic when space is constrained)</li>
 * </ol>
 */
@PageTitle("Breadcrumb – Holon Demo")
@Route(value = "breadcrumb", layout = DemoMainLayout.class)
public class BreadcrumbDemoView extends Div {

    public BreadcrumbDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Breadcrumb");

        var desc = new Paragraph(
                "Accessible navigation trail rendered by the standard Vaadin Breadcrumbs component. " +
                "Each BreadcrumbsItem with a path renders as a link; the last, path-less item represents " +
                "the current page. Separators are rendered automatically by the component. " +
                "Items can carry a prefix icon, and long trails collapse into an overflow menu.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(manualExample());
        examples.add(prefixIconsExample());
        examples.add(overflowExample());

        add(title, desc, examples);
    }

    // ── Example builders ────────────────────────────────────────────────────

    private DemoExample manualExample() {
        var bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
        bc.add(
                new BreadcrumbsItem("Home", "/"),
                new BreadcrumbsItem("Components", "/components"),
                new BreadcrumbsItem("Breadcrumb")
        );

        return new DemoExample("Manual Composition", bc, """
                // Separators and the current-page marker are rendered automatically.
                Breadcrumbs bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
                bc.add(
                    new BreadcrumbsItem("Home",       "/"),
                    new BreadcrumbsItem("Components", "/components"),
                    new BreadcrumbsItem("Breadcrumb")    // current page — not a link
                );
                """);
    }

    private DemoExample prefixIconsExample() {
        var bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
        bc.add(
                new BreadcrumbsItem("Home", "/", LucideIcon.HOME.create()),
                new BreadcrumbsItem("Orders", "/orders", LucideIcon.PACKAGE.create()),
                new BreadcrumbsItem("Order Details")
        );

        return new DemoExample("Prefix Icons", bc, """
                // An item can include an icon (or other content) in its prefix slot.
                Breadcrumbs bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
                bc.add(
                    new BreadcrumbsItem("Home",   "/",       LucideIcon.HOME.create()),
                    new BreadcrumbsItem("Orders", "/orders", LucideIcon.PACKAGE.create()),
                    new BreadcrumbsItem("Order Details")
                );
                """);
    }

    private DemoExample overflowExample() {
        var bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
        bc.add(
                new BreadcrumbsItem("Home", "/"),
                new BreadcrumbsItem("Catalog", "/catalog"),
                new BreadcrumbsItem("Electronics", "/catalog/electronics"),
                new BreadcrumbsItem("Computers", "/catalog/electronics/computers"),
                new BreadcrumbsItem("Laptops", "/catalog/electronics/computers/laptops"),
                new BreadcrumbsItem("Model X1")
        );
        bc.setWidth("300px");

        return new DemoExample("Overflow", bc, """
                // When items don't fit, leading items collapse into an overflow menu.
                // The last item (current page) never collapses.
                Breadcrumbs bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
                bc.add(
                    new BreadcrumbsItem("Home",        "/"),
                    new BreadcrumbsItem("Catalog",     "/catalog"),
                    new BreadcrumbsItem("Electronics", "/catalog/electronics"),
                    new BreadcrumbsItem("Computers",   "/catalog/electronics/computers"),
                    new BreadcrumbsItem("Laptops",     "/catalog/electronics/computers/laptops"),
                    new BreadcrumbsItem("Model X1")
                );
                bc.setWidth("300px");
                """);
    }
}

