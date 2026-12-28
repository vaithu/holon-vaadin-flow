package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.NativeButtonBuilder;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


@PageTitle("NativeButton – Holon Demo")
@Route(value = "native-button", layout = DemoMainLayout.class)
public class NativeButtonDemoView extends Div {

    public NativeButtonDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("NativeButton");

        var desc = new Paragraph(
                "NativeButtonBuilder creates HTML <button> elements — "
                + "lighter than Vaadin Button, useful for custom-styled actions.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(basicExample());
        examples.add(styledExample());

        add(title, desc, examples);
    }

    private DemoExample basicExample() {
        var btn = NativeButtonBuilder.create()
                .text("Click Me")
                .onClick(e -> Notification.show("Native button clicked"))
                .build();

        return new DemoExample("Basic NativeButton", btn, """
                NativeButtonBuilder.create()
                    .text("Click Me")
                    .onClick(e -> Notification.show("Clicked"))
                    .build();""");
    }

    private DemoExample styledExample() {
        var primary = NativeButtonBuilder.create()
                .text("Primary")
                .styleName(CssClasses.CLASS_BTN_PRIMARY)
                .build();

        var secondary = NativeButtonBuilder.create()
                .text("Secondary")
                .styleName(CssClasses.CLASS_BTN_SECONDARY)
                .build();

        var disabled = NativeButtonBuilder.create()
                .text("Disabled")
                .enabled(false)
                .build();

        var layout = LayoutBuilder.create(primary, secondary, disabled).horizontal().gap(Gap.MEDIUM).build();

        return new DemoExample("With CSS Classes", layout, """
                NativeButtonBuilder.create()
                    .text("Primary")
                    .styleName(CssClasses.CLASS_BTN_PRIMARY)
                    .build();
                NativeButtonBuilder.create()
                    .text("Disabled")
                    .enabled(false)
                    .build();""");
    }
}
