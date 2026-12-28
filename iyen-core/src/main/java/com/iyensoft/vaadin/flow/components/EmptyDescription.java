/*
 * Copyright 2016-2024 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * Description slot of an {@link Empty} component.
 *
 * <p>Supports plain text, Holon {@link Localizable} (resolved on attach and on explicit set),
 * and arbitrary child components.</p>
 *
 * @see Empty
 */
@StyleSheet("context://empty.css")
public class EmptyDescription extends Div  {

    private Localizable localizable;

    // --- Constructors ---

    /**
     * Creates a description with a plain text string.
     *
     * @param text the description text
     */
    public EmptyDescription(String text) {
        addClassName(CssClasses.CLASS_EMPTY_DESCRIPTION);
        setText(text);
    }

    /**
     * Creates a description backed by a {@link Localizable} message.
     * The text is resolved using the current locale; re-resolved on each attach.
     *
     * @param localizable the localizable message
     */
    public EmptyDescription(Localizable localizable) {
        addClassName(CssClasses.CLASS_EMPTY_DESCRIPTION);
        setLocalizableText(localizable);
    }

    /**
     * Creates a description containing arbitrary child components.
     *
     * @param components child components
     */
    public EmptyDescription(Component... components) {
        addClassName(CssClasses.CLASS_EMPTY_DESCRIPTION);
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

