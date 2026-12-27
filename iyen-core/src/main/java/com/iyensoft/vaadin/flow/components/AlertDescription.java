package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * Description slot of an {@link Alert}.
 *
 * <p>Supports plain text, Holon {@link Localizable} (resolved on attach and on explicit set),
 * and arbitrary child components.</p>
 */
@StyleSheet("context://alert.css")
public class AlertDescription extends Div {

    private Localizable localizable;

    // --- Constructors ---

    /**
     * Creates a description with a plain text string.
     *
     * @param text the description text
     */
    public AlertDescription(String text) {
        addClassName(CssClasses.CLASS_ALERT_DESCRIPTION);
        setText(text);
    }

    /**
     * Creates a description backed by a {@link Localizable} message.
     * The text is resolved using the current locale; re-resolved on each attach.
     *
     * @param localizable the localizable message
     */
    public AlertDescription(Localizable localizable) {
        addClassName(CssClasses.CLASS_ALERT_DESCRIPTION);
        setLocalizableText(localizable);
    }

    /**
     * Creates a description containing arbitrary child components.
     *
     * @param components child components
     */
    public AlertDescription(Component... components) {
        addClassName(CssClasses.CLASS_ALERT_DESCRIPTION);
        add(components);
    }

    // --- Public API ---

    /**
     * Updates the description text from a {@link Localizable} message.
     * Resolves immediately if a locale is available; always re-resolves on the next attach.
     *
     * @param localizable the localizable message (not null)
     */
    public void setLocalizableText(Localizable localizable) {
        this.localizable = localizable;
        LocalizationProvider.localize(localizable).ifPresent(super::setText);
    }

    // --- Lifecycle ---

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        if (this.localizable != null) {
            LocalizationProvider.localize(this.localizable).ifPresent(super::setText);
        }
    }
}

