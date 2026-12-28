package com.iyensoft.vaadin.flow.components;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.iyensoft.vaadin.flow.components.LanguageSelector.Language;
import com.iyensoft.vaadin.flow.components.LanguageSelector.LanguageChangeEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;

/** The language selector on the sign-in page and on the sign-up page. */
class SignInPageLanguageTest {

    private static final Language ENGLISH = new Language("en", "English");
    private static final Language TAMIL = new Language("ta", "தமிழ்");

    @SuppressWarnings("unchecked")
    private static void choose(LanguageSelector selector, String code) {
        ((HasValue<?, String>) selector.getChildren().findFirst().orElseThrow()).setValue(code);
    }

    private static Component firstChildOfTheCard(Component selector) {
        Component card = selector.getParent().orElseThrow();
        return card.getChildren().findFirst().orElseThrow();
    }

    @Test
    void signInPage_hasNoSelectorByDefault() {
        SignInPage page = Components.signInPage().build();

        assertThat(page.getLanguageSelector().isVisible()).isFalse();
    }

    @Test
    void signInPage_showsTheLanguagesGivenAndTheOneInUse() {
        SignInPage page = Components.signInPage().languages(ENGLISH, TAMIL).selectedLanguage("ta").build();

        assertThat(page.getLanguageSelector().isVisible()).isTrue();
        assertThat(page.getLanguageSelector().getLanguageCodes()).containsExactly("en", "ta");
        assertThat(page.getLanguageSelector().getSelected()).isEqualTo("ta");
    }

    @Test
    void signInPage_putsTheSelectorFirst_aboveTheHeadingAndTheFields() {
        SignInPage page = Components.signInPage().languages(ENGLISH, TAMIL).build();

        assertThat(firstChildOfTheCard(page.getLanguageSelector())).isSameAs(page.getLanguageSelector());
    }

    @Test
    void signInPage_reportsAChoiceToTheListener() {
        List<LanguageChangeEvent> events = new ArrayList<>();
        SignInPage page = Components.signInPage().languages(ENGLISH, TAMIL).selectedLanguage("en")
                .withLanguageListener(events::add).build();

        choose(page.getLanguageSelector(), "ta");

        assertThat(events).hasSize(1);
        assertThat(events.get(0).getLanguage()).isEqualTo("ta");
    }

    @Test
    void signInPage_settingTheLanguageInUse_doesNotReportAChoice() {
        List<LanguageChangeEvent> events = new ArrayList<>();
        SignInPage page = Components.signInPage().languages(ENGLISH, TAMIL).withLanguageListener(events::add).build();

        page.setSelectedLanguage("ta");

        assertThat(events).isEmpty();
    }

    @Test
    void signUpPage_hasNoSelectorByDefault() {
        SignUpPage page = Components.signUpPage().build();

        assertThat(page.getLanguageSelector().isVisible()).isFalse();
    }

    @Test
    void signUpPage_putsTheSelectorFirst_andReportsAChoice() {
        List<LanguageChangeEvent> events = new ArrayList<>();
        SignUpPage page = Components.signUpPage().languages(ENGLISH, TAMIL).selectedLanguage("en")
                .withLanguageListener(events::add).build();

        choose(page.getLanguageSelector(), "ta");

        assertThat(firstChildOfTheCard(page.getLanguageSelector())).isSameAs(page.getLanguageSelector());
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getLanguage()).isEqualTo("ta");
    }

}
