/*
 * Copyright 2016-2026 Axioma srl.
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
package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultMobileSectionBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;

/**
 * Builder to create a titled group of key/value rows (or any components). It renders as a grouped inset list on iOS, a
 * flat list on Android and a card with a two-column grid on desktop.
 *
 * <pre>{@code
 * Div account = Components.mobileSection("Account")
 *         .row("Email", "jane@acme.com")
 *         .row("Status", "Active", MobileDetail.Tone.SUCCESS)
 *         .build();
 * }</pre>
 *
 * @since 12.0.1
 *
 * @see MobileDetail
 */
public interface MobileSectionBuilder {

    /**
     * Sets a small subtitle shown above the section title.
     * @param text the subtitle (not null)
     * @return this
     */
    MobileSectionBuilder subtitle(String text);

    /**
     * Adds a label/value row.
     * @param label the row label (not null)
     * @param value the row value (not null)
     * @return this
     */
    MobileSectionBuilder row(String label, String value);

    /**
     * Adds a label/value row with a localizable label.
     * @param label the localizable row label (not null)
     * @param value the row value (not null)
     * @return this
     */
    MobileSectionBuilder row(Localizable label, String value);

    /**
     * Adds a label/value row whose value is tinted by the given tone.
     * @param label the row label (not null)
     * @param value the row value (not null)
     * @param tone the value tone (not null)
     * @return this
     */
    MobileSectionBuilder row(String label, String value, MobileDetail.Tone tone);

    /**
     * Adds a label row whose value is a component.
     * @param label the row label (not null)
     * @param value the value component (not null)
     * @param tone the value tone (not null)
     * @return this
     */
    MobileSectionBuilder row(String label, Component value, MobileDetail.Tone tone);

    /**
     * Adds a two-line row with a trailing value, e.g. an order.
     * @param title the row title (not null)
     * @param subtitle the row subtitle (not null)
     * @param value the trailing value (not null)
     * @param trailing an optional component shown under the value, may be {@code null}
     * @return this
     */
    MobileSectionBuilder item(String title, String subtitle, String value, Component trailing);

    /**
     * Adds components as full-width rows, e.g. form fields.
     * @param components the components to add
     * @return this
     */
    MobileSectionBuilder add(Component... components);

    /**
     * Builds the section.
     * @return the section {@link Div}
     */
    Div build();

    /**
     * Creates a new {@link MobileSectionBuilder}.
     * @param title the section title, {@code null} for an untitled section
     * @return a new builder
     */
    static MobileSectionBuilder create(String title) {
        return new DefaultMobileSectionBuilder(title);
    }

    /**
     * Creates a new {@link MobileSectionBuilder} with a localizable title.
     * @param title the localizable section title (not null)
     * @return a new builder
     */
    static MobileSectionBuilder create(Localizable title) {
        return new DefaultMobileSectionBuilder(MobileDetail.text(title));
    }

}
