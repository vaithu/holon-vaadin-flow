package com.iyensoft.vaadin.flow.components.i18n;

import com.holonplatform.core.i18n.Localizable;

/** Localizable text for the page that accepts a new password. */
public final class ResetPasswordPageI18N {

    private ResetPasswordPageI18N() {}

    private static Localizable of(String message, String messageCode) {
        return Localizable.builder().message(message).messageCode(messageCode).build();
    }

    public static final Localizable HEADING = of("Reset Your Password", "resetpasswordpage.heading");
    public static final Localizable SUBTITLE = of("Choose a new password for your account.",
            "resetpasswordpage.subtitle");
    public static final Localizable PASSWORD_LABEL = of("New password", "resetpasswordpage.password.label");
    public static final Localizable PASSWORD_REQUIRED = of("New password is required",
            "resetpasswordpage.password.required");
    public static final Localizable CONFIRM_PASSWORD_LABEL = of("Confirm new password",
            "resetpasswordpage.confirm.label");
    public static final Localizable CONFIRM_PASSWORD_REQUIRED = of("Please confirm your new password",
            "resetpasswordpage.confirm.required");
    public static final Localizable PASSWORDS_DO_NOT_MATCH = of("The passwords do not match",
            "resetpasswordpage.passwords.nomatch");
    public static final Localizable SUBMIT = of("Reset Password", "resetpasswordpage.submit");
    public static final Localizable SIGN_IN_PROMPT = of("Remembered your password? ",
            "resetpasswordpage.signin.prompt");
    public static final Localizable SIGN_IN_LINK = of("Sign in", "resetpasswordpage.signin.link");
    public static final Localizable BRAND_TITLE = of("TailAdmin", "resetpasswordpage.brand.title");
    public static final Localizable BRAND_TEXT = of("Free and Open-Source Tailwind CSS Admin Dashboard Template",
            "resetpasswordpage.brand.text");
}
