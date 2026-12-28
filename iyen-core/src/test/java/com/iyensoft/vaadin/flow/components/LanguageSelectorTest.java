package com.iyensoft.vaadin.flow.components;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.iyensoft.vaadin.flow.components.LanguageSelector.Language;
import com.iyensoft.vaadin.flow.components.LanguageSelector.LanguageChangeEvent;
import com.vaadin.flow.component.HasValue;

class LanguageSelectorTest {

    private static final Language ENGLISH = new Language("en", "English");
    private static final Language TAMIL = new Language("ta", "தமிழ்");

    @SuppressWarnings("unchecked")
    private static HasValue<?, String> field(LanguageSelector selector) {
        return (HasValue<?, String>) selector.getChildren().findFirst().orElseThrow();
    }

    @Test
    void withoutLanguages_isHidden() {
        LanguageSelector selector = new LanguageSelector();

        assertThat(selector.isVisible()).isFalse();
        assertThat(selector.getSelected()).isNull();
        assertThat(selector.getLanguageCodes()).isEmpty();
    }

    @Test
    void setLanguages_showsTheSelectorAndKeepsTheOrder() {
        LanguageSelector selector = new LanguageSelector();

        selector.setLanguages(ENGLISH, TAMIL);

        assertThat(selector.isVisible()).isTrue();
        assertThat(selector.getLanguageCodes()).containsExactly("en", "ta");
    }

    @Test
    void setLanguages_withNone_hidesTheSelectorAgain() {
        LanguageSelector selector = new LanguageSelector();
        selector.setLanguages(ENGLISH, TAMIL);

        selector.setLanguages();

        assertThat(selector.isVisible()).isFalse();
    }

    @Test
    void setSelected_showsTheLanguageWithoutFiringAChange() {
        LanguageSelector selector = new LanguageSelector();
        selector.setLanguages(ENGLISH, TAMIL);
        List<LanguageChangeEvent> events = new ArrayList<>();
        selector.addLanguageChangeListener(events::add);

        selector.setSelected("ta");

        assertThat(selector.getSelected()).isEqualTo("ta");
        assertThat(events).isEmpty();
    }

    @Test
    void setSelected_ignoresALanguageThatIsNotOffered() {
        LanguageSelector selector = new LanguageSelector();
        selector.setLanguages(ENGLISH, TAMIL);
        selector.setSelected("en");

        selector.setSelected("fr");

        assertThat(selector.getSelected()).isEqualTo("en");
    }

    @Test
    void aChoiceByTheUser_firesAChangeWithTheLanguageCode() {
        LanguageSelector selector = new LanguageSelector();
        selector.setLanguages(ENGLISH, TAMIL);
        selector.setSelected("en");
        List<LanguageChangeEvent> events = new ArrayList<>();
        selector.addLanguageChangeListener(events::add);

        field(selector).setValue("ta");

        assertThat(events).hasSize(1);
        assertThat(events.get(0).getLanguage()).isEqualTo("ta");
        assertThat(selector.getSelected()).isEqualTo("ta");
    }

    @Test
    void setLanguages_keepsTheLanguageInUseWhenItIsStillOffered() {
        LanguageSelector selector = new LanguageSelector();
        selector.setLanguages(ENGLISH, TAMIL);
        selector.setSelected("ta");

        selector.setLanguages(TAMIL, ENGLISH);

        assertThat(selector.getSelected()).isEqualTo("ta");
        assertThat(selector.getLanguageCodes()).containsExactly("ta", "en");
    }

    @Test
    void language_rejectsAnEmptyCodeOrLabel() {
        assertThatThrownBy(() -> new Language("", "English")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Language(null, "English")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Language("en", " ")).isInstanceOf(IllegalArgumentException.class);
    }

}
