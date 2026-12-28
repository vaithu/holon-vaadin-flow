package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ResetPasswordPage;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

@PageTitle("Reset Password – Holon Demo")
@Route(value = "reset-password", layout = DemoMainLayout.class)
public class ResetPasswordPageDemoView extends Div {

    public ResetPasswordPageDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        H1 title = new H1("Reset Password");
        Paragraph description = new Paragraph(
                "Choose a new password and confirm it. Your application must validate the reset token and "
                        + "update the account in the password-reset listener.");

        ResetPasswordPage page = Components.resetPasswordPage()
                .styleName(CssClasses.CLASS_IYEN_PASSWORD_RESET_BOXED)
                .withPasswordResetListener(e -> notify("Password reset submitted (demo only)."))
                .withBackToSignInListener(e -> notify("Back to sign in clicked"))
                .build();

        DemoExample example = new DemoExample("Reset password", page, """
                ResetPasswordPage page = Components.resetPasswordPage()
                    .withPasswordResetListener(e -> {
                        // Validate the reset token and securely update the account.
                        updatePassword(resetToken, e.getPassword());
                    })
                    .withBackToSignInListener(e -> UI.getCurrent().navigate("sign-in"))
                    .build();
                """);

        add(title, description, example);
    }

    private static void notify(String message) {
        Notification notification = Notification.show(message, 3000, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(NotificationVariant.INFO);
    }
}
