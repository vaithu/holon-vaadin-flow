package com.iyensoft.vaadin.flow.components;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.ValidatableInput;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SignUpPageTest {

    private static ValidatableInput<String> requiredText(String label) {
        return Input.string().label(label).validatable().required("required").build();
    }

    private static SignUpPage filledPage() {
        SignUpPage page = Components.signUpPage()
                .field("company", requiredText("Company"))
                .field("country", Input.string().label("Country").build())
                .build();
        page.getFirstNameField().setValue("Asha");
        page.getLastNameField().setValue("Rao");
        page.getEmailField().setValue("asha@example.com");
        page.getPasswordField().setValue("a-long-password-1");
        page.getAgreeTermsCheckbox().setValue(true);
        return page;
    }

    @Test
    void addedFields_areReadableByNameAndKeepTheirOrder() {
        SignUpPage page = filledPage();

        assertThat(page.getField("company")).isNotNull();
        assertThat(page.getField("missing")).isNull();
        assertThat(page.getFieldValues().keySet()).containsExactly("company", "country");
    }

    @Test
    void addedFields_areRenderedAboveThePersonalDetails() {
        SignUpPage page = filledPage();

        var container = page.getField("company").getComponent().getParent().orElseThrow();
        List<Object> children = new ArrayList<>(container.getChildren().toList());

        assertThat(children.indexOf(page.getField("company").getComponent())).isEqualTo(0);
        assertThat(children.indexOf(page.getField("country").getComponent())).isEqualTo(1);
        assertThat(children.indexOf(page.getEmailField().getComponent()))
                .isGreaterThan(children.indexOf(page.getField("country").getComponent()));
    }

    @Test
    void invalidAddedField_blocksTheSignUp() {
        SignUpPage page = filledPage();
        List<SignUpPage.SignUpEvent> events = new ArrayList<>();
        page.addSignUpListener(events::add);

        page.getSignUpButton().click();

        assertThat(events).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void validAddedFields_reachTheListenerAndTheRegistrar() {
        SignUpPage page = filledPage();
        ((Input<String>) page.getField("company")).setValue("Acme Traders");
        ((Input<String>) page.getField("country")).setValue("IN");
        List<SignUpPage.SignUpEvent> events = new ArrayList<>();
        AtomicReference<Map<String, Object>> registered = new AtomicReference<>();
        page.addSignUpListener(events::add);
        page.setRegistrar((first, last, email, password, fields) -> {
            registered.set(fields);
            return SignUpPage.RegistrationResult.invalidInput("stay");
        });

        page.getSignUpButton().click();

        assertThat(events).hasSize(1);
        assertThat(events.get(0).getFieldValue("company", String.class)).isEqualTo("Acme Traders");
        assertThat(events.get(0).getFieldValues()).containsEntry("country", "IN");
        assertThat(registered.get()).containsEntry("company", "Acme Traders").containsEntry("country", "IN");
    }

    @Test
    void registrarWithoutAFieldsMethod_stillGetsTheFourPlainArguments() {
        SignUpPage page = Components.signUpPage().build();
        page.getFirstNameField().setValue("Asha");
        page.getLastNameField().setValue("Rao");
        page.getEmailField().setValue("asha@example.com");
        page.getPasswordField().setValue("a-long-password-1");
        page.getAgreeTermsCheckbox().setValue(true);
        AtomicReference<String> email = new AtomicReference<>();
        page.setRegistrar((first, last, mail, password) -> {
            email.set(mail);
            return SignUpPage.RegistrationResult.invalidInput("stay");
        });

        page.getSignUpButton().click();

        assertThat(email.get()).isEqualTo("asha@example.com");
    }

    @Test
    @SuppressWarnings("unchecked")
    void reset_clearsTheAddedFields() {
        SignUpPage page = filledPage();
        ((Input<String>) page.getField("company")).setValue("Acme Traders");

        page.reset();

        assertThat(page.getFieldValues().values()).containsOnlyNulls();
    }

    @Test
    void addField_rejectsBadArguments() {
        SignUpPage page = new SignUpPage();
        page.addField("company", requiredText("Company"));

        assertThatThrownBy(() -> page.addField("company", requiredText("Again")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> page.addField("", requiredText("x"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> page.addField("x", null)).isInstanceOf(IllegalArgumentException.class);
    }
}
