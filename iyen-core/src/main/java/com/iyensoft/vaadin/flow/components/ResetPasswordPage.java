package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ValidatableInput;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.i18n.ResetPasswordPageI18N;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.i18n.LocaleChangeEvent;
import com.vaadin.flow.i18n.LocaleChangeObserver;
import com.vaadin.flow.shared.Registration;

import java.util.Objects;

/**
 * Generic, theme-agnostic page for setting a new password.
 *
 * <p>This component validates that both password fields are filled and match, then fires a
 * {@link PasswordResetEvent}. The application must validate the reset token, enforce its password
 * policy, and securely update the account in its listener.
 */
@StyleSheet("context://reset-password-form.css")
public class ResetPasswordPage extends Div implements LocaleChangeObserver {

    private static final String CLASS_ROOT = CssClasses.CLASS_IYEN_PASSWORD_RESET;

    private static final String DEFAULT_BRAND_LOGO_SVG = """
            <svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 24 24" fill="none"
                 stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">
              <path d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6"/>
            </svg>
            """;

    private final Div formSide = new Div();
    private final Div brandSide = new Div();
    private final H1 heading = new H1();
    private final Paragraph subtitle = new Paragraph();
    private final ValidatableInput<String> passwordField = Input.password()
            .label(ResetPasswordPageI18N.PASSWORD_LABEL)
            .revealButtonVisible(true)
            .fullWidth()
            .styleName(CLASS_ROOT + CssClasses.CLASS_MODIFIER_PASSWORD)
            .validatable()
            .required(ResetPasswordPageI18N.PASSWORD_REQUIRED)
            .build();
    private final ValidatableInput<String> confirmPasswordField = Input.password()
            .label(ResetPasswordPageI18N.CONFIRM_PASSWORD_LABEL)
            .revealButtonVisible(true)
            .fullWidth()
            .styleName(CLASS_ROOT + CssClasses.CLASS_MODIFIER_CONFIRM_PASSWORD)
            .validatable()
            .required(ResetPasswordPageI18N.CONFIRM_PASSWORD_REQUIRED)
            .build();
    private final Button submitButton = ButtonBuilder.create()
            .text(ResetPasswordPageI18N.SUBMIT)
            .primary()
            .styleName(CLASS_ROOT + CssClasses.CLASS_MODIFIER_SUBMIT)
            .withClickListener(e -> firePasswordReset())
            .build();
    private final Div signInRow = new Div();
    private final Span signInPrompt = new Span();
    private final Span signInLink = new Span();
    private final Div errorMessage = new Div();
    private final Div successMessage = new Div();
    private final H2 brandTitle = new H2();
    private final Paragraph brandText = new Paragraph();
    private final Div brandLogo = new Div();

    private Localizable headingText = ResetPasswordPageI18N.HEADING;
    private Localizable subtitleText = ResetPasswordPageI18N.SUBTITLE;
    private Localizable signInPromptText = ResetPasswordPageI18N.SIGN_IN_PROMPT;
    private Localizable signInLinkText = ResetPasswordPageI18N.SIGN_IN_LINK;
    private Localizable brandTitleText = ResetPasswordPageI18N.BRAND_TITLE;
    private Localizable brandTextText = ResetPasswordPageI18N.BRAND_TEXT;

    public ResetPasswordPage() {
        addClassName(CLASS_ROOT);
        buildFormSide();
        buildBrandSide();
        add(formSide, brandSide);
        localizeStaticTexts();
    }

    private void buildFormSide() {
        formSide.addClassName(CLASS_ROOT + CssClasses.CLASS_FORM_SIDE);
        Div card = new Div();
        card.addClassName(CLASS_ROOT + CssClasses.CLASS_CARD);
        heading.addClassName(CLASS_ROOT + CssClasses.CLASS_HEADING);
        subtitle.addClassName(CLASS_ROOT + CssClasses.CLASS_SUBTITLE);
        submitButton.addClickShortcut(Key.ENTER);

        errorMessage.addClassName(CLASS_ROOT + CssClasses.CLASS_ERROR);
        errorMessage.setVisible(false);
        successMessage.addClassName(CLASS_ROOT + CssClasses.CLASS_SUCCESS);
        successMessage.setVisible(false);

        signInRow.addClassName(CLASS_ROOT + CssClasses.CLASS_SIGNIN);
        signInLink.addClassName(CLASS_ROOT + CssClasses.CLASS_LINK);
        signInLink.addClickListener(e -> fireEvent(new BackToSignInEvent(this, true)));
        signInRow.add(signInPrompt, signInLink);

        Div fields = new Div(passwordField.getComponent(), confirmPasswordField.getComponent());
        fields.addClassName(CLASS_ROOT + CssClasses.CLASS_FIELDS);
        card.add(heading, subtitle, errorMessage, successMessage, fields, submitButton, signInRow);
        formSide.add(card);
    }

    private void buildBrandSide() {
        brandSide.addClassName(CLASS_ROOT + CssClasses.CLASS_BRAND_SIDE);
        brandLogo.addClassName(CLASS_ROOT + CssClasses.CLASS_BRAND_LOGO);
        brandLogo.add(new Html(DEFAULT_BRAND_LOGO_SVG));
        brandTitle.addClassName(CLASS_ROOT + CssClasses.CLASS_BRAND_TITLE);
        brandText.addClassName(CLASS_ROOT + CssClasses.CLASS_BRAND_TEXT);

        Div content = new Div(brandLogo, brandTitle, brandText);
        content.addClassName(CLASS_ROOT + CssClasses.CLASS_BRAND_CONTENT);
        brandSide.add(content);
    }

    private void firePasswordReset() {
        if (!passwordField.isValid() || !confirmPasswordField.isValid()) {
            return;
        }
        String password = passwordField.getValue();
        if (!Objects.equals(password, confirmPasswordField.getValue())) {
            setErrorMessage(localize(ResetPasswordPageI18N.PASSWORDS_DO_NOT_MATCH));
            setSuccessMessage(null);
            return;
        }
        setErrorMessage(null);
        setSuccessMessage(null);
        fireEvent(new PasswordResetEvent(this, true, password));
    }

    private void localizeStaticTexts() {
        heading.setText(localize(headingText));
        subtitle.setText(localize(subtitleText));
        signInPrompt.setText(localize(signInPromptText));
        signInLink.setText(localize(signInLinkText));
        brandTitle.setText(localize(brandTitleText));
        brandText.setText(localize(brandTextText));
    }

    private static String localize(Localizable text) {
        return LocalizationProvider.localize(text)
                .orElseGet(() -> text.getMessage() == null ? "" : text.getMessage());
    }

    @Override
    public void localeChange(LocaleChangeEvent event) {
        localizeStaticTexts();
    }

    public void setHeading(String text) {
        headingText = Localizable.of(text);
        heading.setText(text);
    }

    public void setSubtitle(String text) {
        subtitleText = Localizable.of(text);
        subtitle.setText(text);
    }

    public void setSignInVisible(boolean visible) {
        signInRow.setVisible(visible);
    }

    public void setBrandingVisible(boolean visible) {
        brandSide.setVisible(visible);
    }

    public void setBrandingTitle(String text) {
        brandTitleText = Localizable.of(text);
        brandTitle.setText(text);
    }

    public void setBrandingText(String text) {
        brandTextText = Localizable.of(text);
        brandText.setText(text);
    }

    public void setBrandingLogo(Component logo) {
        brandLogo.removeAll();
        if (logo != null) {
            brandLogo.add(logo);
        }
    }

    public void setErrorMessage(String message) {
        setMessage(errorMessage, message);
    }

    public void setSuccessMessage(String message) {
        setMessage(successMessage, message);
    }

    private static void setMessage(Div component, String message) {
        if (message == null || message.isBlank()) {
            component.setText("");
            component.setVisible(false);
        } else {
            component.setText(message);
            component.setVisible(true);
        }
    }

    public void reset() {
        passwordField.clear();
        confirmPasswordField.clear();
        setErrorMessage(null);
        setSuccessMessage(null);
    }

    public ValidatableInput<String> getPasswordField() {
        return passwordField;
    }

    public ValidatableInput<String> getConfirmPasswordField() {
        return confirmPasswordField;
    }

    public Button getSubmitButton() {
        return submitButton;
    }

    public Registration addPasswordResetListener(ComponentEventListener<PasswordResetEvent> listener) {
        return addListener(PasswordResetEvent.class, listener);
    }

    public Registration addBackToSignInListener(ComponentEventListener<BackToSignInEvent> listener) {
        return addListener(BackToSignInEvent.class, listener);
    }

    /** Event fired with the new password after the fields are valid and match. */
    public static class PasswordResetEvent extends ComponentEvent<ResetPasswordPage> {

        private final String password;

        public PasswordResetEvent(ResetPasswordPage source, boolean fromClient, String password) {
            super(source, fromClient);
            this.password = password;
        }

        public String getPassword() {
            return password;
        }
    }

    /** Event fired when the user follows the link back to sign-in. */
    public static class BackToSignInEvent extends ComponentEvent<ResetPasswordPage> {

        public BackToSignInEvent(ResetPasswordPage source, boolean fromClient) {
            super(source, fromClient);
        }
    }
}
