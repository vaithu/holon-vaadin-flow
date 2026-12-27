package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.ComponentView;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


/**
 * Demo page for the {@link ComponentView} component.
 *
 * <p>Demonstrates the semantic main container and section headings.
 */
@PageTitle("ComponentView – Holon Demo")
@Route(value = "component-view", layout = DemoMainLayout.class)
public class ComponentViewDemoView extends Div {

    public ComponentViewDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("ComponentView");

        var desc = new Paragraph(
                "A semantic <main> page section that groups related component demonstrations. " +
                "addH2(text) appends a styled <h2> heading. Add other components directly " +
                "to the view for a documentation or showcase page.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(headingOnlyExample());

        add(title, desc, examples);
    }

    // ── Example builders ────────────────────────────────────────────────────

    private DemoExample headingOnlyExample() {
        var cv = new ComponentView();
        cv.addH2("My Section");

        return new DemoExample("Heading Only", cv, """
                ComponentView cv = new ComponentView();
                cv.addH2("My Section");
                """);
    }

}
