package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.components.builders.NotificationBuilder;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.iyensoft.vaadin.flow.components.Responsive;


@PageTitle("Notification – Holon Demo")
@Route(value = "notification", layout = DemoMainLayout.class)
public class NotificationDemoView extends Div {

    public NotificationDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Notification");

        var desc = new Paragraph(
                "NotificationBuilder provides a fluent API for Vaadin Notifications. "
                + "Supports theme variants (success, error, warning, contrast, primary), "
                + "positioning, duration, close button, and icon.");

        var examples = Responsive.flex().column().gapL().build();

        examples.add(defaultExample());
        examples.add(variantsExample());
        examples.add(positionsExample());
        examples.add(closeButtonExample());
        examples.add(stretchExample());
        examples.add(iconExample());
        examples.add(actionExample());
        examples.add(linkExample());
        examples.add(shortcutExample());
        examples.add(contentLengthExample());
        examples.add(new DemoExample("Form save notification",
                button("Preview saved notification", () -> Components.notification()
                        .success().duration(3000).topEnd().closeButton(true).text("Customer saved").open()),
                "Components.notification().success().duration(3000).topEnd().closeButton(true)\n"
                        + "    .text(\"Customer saved\").open();"));
        examples.add(new DemoExample("Persistent save errors",
                button("Preview save error", () -> Components.notification().error().autoClose(false).topEnd()
                        .text("Customer could not be saved. Check the account details and try again.").open()),
                "Components.notification().error().autoClose(false).topEnd().text(message).open();"));
        examples.add(new DemoExample("Persistent warnings",
                button("Preview save warning", () -> Components.notification().warning().autoClose(false).topEnd()
                        .text("Review the customer details before saving.").open()),
                "Components.notification().warning().autoClose(false).topEnd().text(message).open();"));

        add(title, desc, examples);
    }

    private static Button button(String text, Runnable action) {
        return Components.button().text(text).withClickListener(e -> action.run()).build();
    }

    private static Button inlineButton(String text, Runnable action) {
        return Components.button().text(text).tertiaryInline().withClickListener(e -> action.run()).build();
    }

    private DemoExample defaultExample() {
        var btn = button("Show Default Notification", () ->
                NotificationBuilder.create()
                        .text("This is a default notification")
                        .duration(3000)
                        .build()
                        .open());

        return new DemoExample("Default", btn, """
                NotificationBuilder.create()
                    .text("This is a default notification")
                    .duration(3000)
                    .build()
                    .open();""");
    }

    private DemoExample variantsExample() {
        var successBtn = button("Success", () ->
                NotificationBuilder.create()
                        .text("Operation completed successfully")
                        .success()
                        .build()
                        .open());

        var errorBtn = button("Error", () ->
                NotificationBuilder.create()
                        .text("Something went wrong")
                        .error()
                        .build()
                        .open());

        var warningBtn = button("Warning", () ->
                NotificationBuilder.create()
                        .text("Please review your input")
                        .warning()
                        .build()
                        .open());

        var contrastBtn = button("Contrast", () ->
                NotificationBuilder.create()
                        .text("Contrast notification")
                        .contrast()
                        .build()
                        .open());

        var primaryBtn = button("Primary", () ->
                NotificationBuilder.create()
                        .text("Primary notification")
                        .primary()
                        .build()
                        .open());

        var layout = LayoutBuilder.create(successBtn, errorBtn, warningBtn, contrastBtn, primaryBtn)
                .horizontal().spacing().build();
        return new DemoExample("Theme Variants", layout, """
                NotificationBuilder.create().text("Success").success().build().open();
                NotificationBuilder.create().text("Error").error().build().open();
                NotificationBuilder.create().text("Warning").warning().build().open();
                NotificationBuilder.create().text("Contrast").contrast().build().open();
                NotificationBuilder.create().text("Primary").primary().build().open();""");
    }

    private DemoExample positionsExample() {
        var topCenter = button("Top Center", () ->
                NotificationBuilder.create()
                        .text("Top center")
                        .topCenter()
                        .duration(2000)
                        .build()
                        .open());

        var bottomEnd = button("Bottom End", () ->
                NotificationBuilder.create()
                        .text("Bottom end")
                        .bottomEnd()
                        .duration(2000)
                        .build()
                        .open());

        var middle = button("Middle", () ->
                NotificationBuilder.create()
                        .text("Middle of the screen")
                        .middle()
                        .duration(2000)
                        .build()
                        .open());

        var layout = LayoutBuilder.create(topCenter, bottomEnd, middle).horizontal().spacing().build();
        return new DemoExample("Positions", layout, """
                NotificationBuilder.create().text("Top center").topCenter().duration(2000).build().open();
                NotificationBuilder.create().text("Bottom end").bottomEnd().duration(2000).build().open();
                NotificationBuilder.create().text("Middle").middle().duration(2000).build().open();""");
    }

    private DemoExample stretchExample() {
        var top = button("Top Stretch", () -> Components.notification()
                .text("Scheduled maintenance tonight at 22:00").warning().topStretch().duration(4000).open());
        var bottom = button("Bottom Stretch", () -> Components.notification()
                .text("Your session will expire soon").bottomStretch().duration(4000).open());
        var start = button("Bottom Start", () -> Components.notification()
                .text("Bottom start").bottomStart().duration(2000).open());
        return new DemoExample("Stretch and start positions", LayoutBuilder.create(top, bottom, start).horizontal().spacing().build(), """
                Components.notification().text("...").warning().topStretch().duration(4000).open();
                Components.notification().text("...").bottomStretch().duration(4000).open();
                Components.notification().text("...").bottomStart().duration(2000).open();""");
    }

    private DemoExample iconExample() {
        var ok = button("Success with icon", () -> Components.notification()
                .icon(LucideIcon.CHECK_CIRCLE).text("Financial report generated").success().topEnd().open());
        var err = button("Error with icon", () -> Components.notification()
                .icon(LucideIcon.TRIANGLE_ALERT).text("Upload failed").error().autoClose(false).topEnd().open());
        return new DemoExample("Icons", LayoutBuilder.create(ok, err).horizontal().spacing().build(), """
                Components.notification().icon(LucideIcon.CHECK_CIRCLE)
                    .text("Financial report generated").success().topEnd().open();
                Components.notification().icon(LucideIcon.TRIANGLE_ALERT)
                    .text("Upload failed").error().autoClose(false).topEnd().open();""");
    }

    private DemoExample actionExample() {
        var retry = button("Retry action", () -> {
            var builder = Components.notification().error().topEnd().duration(0);
            var notification = builder.build();
            var action = inlineButton("Retry", notification::close);
            builder.text("Connection lost.").div(new Div(action)).open();
        });
        var undo = button("Undo action", () -> {
            var builder = Components.notification().bottomStart().duration(8000);
            var notification = builder.build();
            var action = inlineButton("Undo", notification::close);
            builder.text("Customer deleted.").div(new Div(action)).open();
        });
        return new DemoExample("Interactive elements", LayoutBuilder.create(retry, undo).horizontal().spacing().build(), """
                var builder = Components.notification().bottomStart().duration(8000);
                var notification = builder.build();
                var undo = Components.button().text("Undo").tertiaryInline()
                    .withClickListener(ev -> notification.close()).build();
                builder.text("Customer deleted.").div(new Div(undo)).open();""");
    }

    private DemoExample linkExample() {
        var btn = button("Notification with link", () -> Components.notification().topEnd()
                .closeButton(true).duration(0)
                .text("Report ready. ").div(new Div(new Anchor("notification", "View report"))).open());
        return new DemoExample("Links", btn, """
                Components.notification().topEnd().closeButton(true).duration(0)
                    .text("Report ready. ").div(new Div(new Anchor("reports", "View report"))).open();""");
    }

    private DemoExample shortcutExample() {
        var btn = button("Keyboard-accessible", () -> {
            var builder = Components.notification().warning().topEnd().duration(0);
            var notification = builder.build();
            var ui = UI.getCurrent();
            var shortcut = ui.addShortcutListener(notification::close, Key.KEY_U, KeyModifier.ALT);
            notification.addOpenedChangeListener(ev -> {
                if (!ev.isOpened()) {
                    shortcut.remove();
                }
            });
            var undo = inlineButton("Undo (Alt+U)", notification::close);
            builder.text("Item archived.").div(new Div(undo)).open();
        });
        return new DemoExample("Keyboard shortcut", btn, """
                var shortcut = ui.addShortcutListener(notification::close, Key.KEY_U, KeyModifier.ALT);
                notification.addOpenedChangeListener(ev -> { if (!ev.isOpened()) shortcut.remove(); });
                // show the shortcut in the button label so it is discoverable""");
    }

    private DemoExample contentLengthExample() {
        var good = button("Do: short preview", () -> Components.notification().middle().duration(5000)
                .closeButton(true)
                .text("Aria Bailey: Yeah, I know. But could you help me with...")
                .div(new Div(new Anchor("notification", "View"))).open());
        var bad = button("Don't: full details", () -> Components.notification().middle().duration(5000)
                .closeButton(true)
                .text("New message from Aria Bailey: Yeah, I know. But could you help me with this. I'm not sure "
                        + "where the bug is in my CSS? The checkmark doesn't get the right color. I'm trying to use "
                        + "the CSS custom properties from our design system, but for some reason it's not working.")
                .open());
        return new DemoExample("Content length", LayoutBuilder.create(good, bad).horizontal().spacing().build(), """
                // Do: show a preview and link to the details
                Components.notification().middle().text("Aria Bailey: Yeah, I know. But could you help me with...")
                    .div(new Div(new Anchor("messages", "View"))).open();
                // Don't: put the whole message in the notification""");
    }

    private DemoExample closeButtonExample() {
        var btn = button("Notification with Close Button", () ->
                NotificationBuilder.create()
                        .text("Close me manually")
                        .closeButton(true)
                        .duration(0)
                        .build()
                        .open());

        return new DemoExample("Close Button", btn, """
                NotificationBuilder.create()
                    .text("Close me manually")
                    .closeButton(true)
                    .duration(0)
                    .build()
                    .open();""");
    }
}
