package com.iyensoft.vaadin.flow.components;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResetPasswordPageTest {

    @Test
    void matchingPasswords_fireResetEvent() {
        ResetPasswordPage page = Components.resetPasswordPage().build();
        List<ResetPasswordPage.PasswordResetEvent> events = new ArrayList<>();
        page.addPasswordResetListener(events::add);
        page.getPasswordField().setValue("new-secret");
        page.getConfirmPasswordField().setValue("new-secret");

        page.getSubmitButton().click();

        assertThat(events).hasSize(1);
        assertThat(events.get(0).getPassword()).isEqualTo("new-secret");
    }

    @Test
    void mismatchedPasswords_doNotFireResetEvent() {
        ResetPasswordPage page = Components.resetPasswordPage().build();
        List<ResetPasswordPage.PasswordResetEvent> events = new ArrayList<>();
        page.addPasswordResetListener(events::add);
        page.getPasswordField().setValue("new-secret");
        page.getConfirmPasswordField().setValue("different-secret");

        page.getSubmitButton().click();

        assertThat(events).isEmpty();
    }

    @Test
    void missingPassword_doesNotFireResetEvent() {
        ResetPasswordPage page = Components.resetPasswordPage().build();
        List<ResetPasswordPage.PasswordResetEvent> events = new ArrayList<>();
        page.addPasswordResetListener(events::add);
        page.getConfirmPasswordField().setValue("new-secret");

        page.getSubmitButton().click();

        assertThat(events).isEmpty();
    }
}
