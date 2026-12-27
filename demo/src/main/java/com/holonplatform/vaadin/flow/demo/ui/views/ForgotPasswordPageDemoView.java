package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.ForgotPasswordPage;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Demo page for the generic {@link ForgotPasswordPage} component.
 */
@PageTitle("Forgot Password – Holon Demo")
@Route(value = "forgot-password", layout = DemoMainLayout.class)
public class ForgotPasswordPageDemoView extends Div {

    public ForgotPasswordPageDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        H1 title = new H1("Forgot Password");
        Paragraph description = new Paragraph(
                "ForgotPasswordPage is a generic, theme-agnostic split \"forgot password\" layout. It "
                        + "sends no email itself — wire its events to your own security layer.");

        Div examples = new Div();
        examples.addClassName(CssClasses.CLASS_DEMO_EXAMPLES);
        examples.add(fullExample(), minimalExample());

        add(title, description, examples);
    }

    private DemoExample fullExample() {
        ForgotPasswordPage reset = Components.forgotPasswordPage()
                .styleName(CssClasses.CLASS_IYEN_RESET_BOXED)
                .withResetPasswordListener(e -> notify("Reset link requested for: " + e.getEmail()))
                .withBackToSignInListener(e -> notify("Back to sign in clicked"))
                .build();

        return new DemoExample("Forgot password — full layout", reset, """
                ForgotPasswordPage reset = Components.forgotPasswordPage()
                    .withResetPasswordListener(e -> sendResetLink(e.getEmail()))
                    .withBackToSignInListener(e -> UI.getCurrent().navigate("sign-in"))
                    .build();

                // Show a server-side error:
                reset.setErrorMessage("We couldn't process that request.");
                """);
    }

    private DemoExample minimalExample() {
        ForgotPasswordPage reset = Components.forgotPasswordPage()
                .styleName(CssClasses.CLASS_IYEN_RESET_BOXED)
                .signIn(false)
                .branding(false)
                .heading("Forgot your password?")
                .subtitle("We'll email you a reset link.")
                .withResetPasswordListener(e -> notify("Reset link requested for: " + e.getEmail()))
                .build();

        return new DemoExample("Forgot password — minimal (form only)", reset, """
                ForgotPasswordPage reset = Components.forgotPasswordPage()
                    .signIn(false)
                    .branding(false)
                    .heading("Forgot your password?")
                    .subtitle("We'll email you a reset link.")
                    .withResetPasswordListener(e -> sendResetLink(e.getEmail()))
                    .build();
                """);
    }

    private static void notify(String message) {
        Notification notification = Notification.show(message, 3000, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.INFO);
    }
}
