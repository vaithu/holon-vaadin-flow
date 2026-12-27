package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.holonplatform.vaadin.flow.components.Input;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.shared.Registration;

/**
 * A small selector for the language of the user interface, for pages shown before sign-in such as
 * {@link SignInPage} and {@link SignUpPage}.
 *
 * <p>
 * The selector only shows the languages it is given, shows the one in use and tells the listener when the user
 * chooses another. It does not change the locale and it does not remember anything: setting the locale of the UI
 * and keeping the choice (for example in a cookie) belong to the application, which does both in its listener.
 * </p>
 *
 * <pre>{@code
 * LanguageSelector selector = new LanguageSelector();
 * selector.setLanguages(new Language("en", "English"), new Language("ta", "தமிழ்"));
 * selector.setSelected("en");
 * selector.addLanguageChangeListener(e -> remember(e.getLanguage()));
 * }</pre>
 *
 * <p>
 * All styling lives in {@code context://language-selector.css}.
 * </p>
 */
@StyleSheet("context://language-selector.css")
public class LanguageSelector extends Div {

    private static final long serialVersionUID = 1L;

    private static final String CLASS_ROOT = CssClasses.CLASS_IYEN_LANGUAGE_SELECTOR;

    /**
     * A language the user can choose.
     *
     * @param code  the language code, for example {@code "en"}; used to set the locale
     * @param label the name shown to the user, in that language
     */
    public record Language(String code, String label) implements java.io.Serializable {

        public Language {
            if (code == null || code.isBlank()) {
                throw new IllegalArgumentException("The language code must not be null or empty");
            }
            if (label == null || label.isBlank()) {
                throw new IllegalArgumentException("The language label must not be null or empty");
            }
        }
    }

    private final Map<String, String> labels = new LinkedHashMap<>();
    private Input<String> select;
    private boolean updating;

    public LanguageSelector() {
        addClassName(CLASS_ROOT);
        setVisible(false);
    }

    /**
     * Sets the languages offered, in the order given. With none, the selector is hidden. The language in use stays
     * selected when it is still offered.
     *
     * @param languages the languages offered
     */
    public void setLanguages(Language... languages) {
        String current = getSelected();
        labels.clear();
        for (Language language : languages) {
            labels.put(language.code(), language.label());
        }
        removeAll();
        select = null;
        if (labels.isEmpty()) {
            setVisible(false);
            return;
        }
        List<String> codes = new ArrayList<>(labels.keySet());
        select = Input.singleSelect(String.class).items(codes).itemCaptionGenerator(labels::get)
                .styleName(CLASS_ROOT + CssClasses.CLASS_MODIFIER_SELECT).ariaLabel("Language", "shell.language_aria").build();
        select.addValueChangeListener(event -> {
            if (!updating && event.getValue() != null) {
                fireEvent(new LanguageChangeEvent(this, event.isUserOriginated(), event.getValue()));
            }
        });
        add(select.getComponent());
        setVisible(true);
        if (current != null && labels.containsKey(current)) {
            setSelected(current);
        }
    }

    /**
     * Shows the language in use. This never fires a {@link LanguageChangeEvent}: only a choice by the user does.
     *
     * @param code the code of a language offered; one that is not offered is ignored
     */
    public void setSelected(String code) {
        if (select == null || code == null || !labels.containsKey(code)) {
            return;
        }
        updating = true;
        try {
            select.setValue(code);
        } finally {
            updating = false;
        }
    }

    /**
     * @return the code of the language shown as in use, or {@code null} when none is offered or selected
     */
    public String getSelected() {
        return select == null ? null : select.getValue();
    }

    /**
     * @return the codes of the languages offered, in order
     */
    public List<String> getLanguageCodes() {
        return List.copyOf(labels.keySet());
    }

    /**
     * Adds a listener called when the user chooses a language.
     *
     * @param listener the listener
     * @return the registration, to remove the listener
     */
    public Registration addLanguageChangeListener(ComponentEventListener<LanguageChangeEvent> listener) {
        return addListener(LanguageChangeEvent.class, listener);
    }

    /** Fired when the user chooses a language. */
    public static class LanguageChangeEvent extends ComponentEvent<LanguageSelector> {

        private static final long serialVersionUID = 1L;

        private final String language;

        public LanguageChangeEvent(LanguageSelector source, boolean fromClient, String language) {
            super(source, fromClient);
            this.language = language;
        }

        /**
         * @return the code of the language the user chose
         */
        public String getLanguage() {
            return language;
        }
    }

}
