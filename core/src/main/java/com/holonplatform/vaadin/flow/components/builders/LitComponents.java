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
package com.holonplatform.vaadin.flow.components.builders;

import java.util.function.Consumer;

/**
 * Component methods shared by every {@link LitRendererBuilder} container.
 *
 * <p>The templates only contain tag names. The client side of a component is loaded only if the
 * application imports it, so for a component not used elsewhere add for example
 * {@code @Uses(Badge.class)} to the view, and verify with a production build.
 *
 * <p>Not offered, because a per-row template alone cannot make them work: Grid, Grid Pro, CRUD and
 * Virtual List (need their own renderers); Dialog, Confirm Dialog, Notification, Context Menu and
 * Popover (opened and targeted per instance); App Layout, Drawer Toggle, Master-Detail Layout,
 * Login Form and Overlay, Dashboard and Board (page level); Upload (needs a server upload target);
 * Charts, Map, Spreadsheet, Rich Text Editor and Cookie Consent (need their own setup).
 *
 * @param <C> the concrete container type
 * @since 12.0.1
 */
public interface LitComponents<C> {

    /**
     * Add any element by tag name. All other methods of this interface delegate here.
     *
     * @param tag          a lower case HTML or custom element name
     * @param configurator element configurator
     * @return this container
     */
    C element(String tag, Consumer<LitElement> configurator);

    /**
     * Render the content only when the bound value is truthy.
     *
     * @param condition a property path such as {@code "item.overdue"}
     * @param content   the conditional content
     * @return this container
     */
    C when(String condition, Consumer<LitElement> content);

    /**
     * Repeat the content for each entry of a list property. Inside the content, bind the current
     * entry as {@code ${each}} or {@code ${each.field}}.
     *
     * @param listPath a property path such as {@code "item.tags"}
     * @param content  the content for one entry
     * @return this container
     */
    C forEach(String listPath, Consumer<LitElement> content);

    // -- Data display ------------------------------------------------

    /** Add a {@code <vaadin-badge>} element. */
    default C badge(Consumer<LitElement> configurator) {
        return element("vaadin-badge", configurator);
    }

    /** Add a {@code <vaadin-card>} element. */
    default C card(Consumer<LitElement> configurator) {
        return element("vaadin-card", configurator);
    }

    /** Add a {@code <vaadin-avatar-group>} element. */
    default C avatarGroup(Consumer<LitElement> configurator) {
        return element("vaadin-avatar-group", configurator);
    }

    /** Add a {@code <vaadin-markdown>} element. */
    default C markdown(Consumer<LitElement> configurator) {
        return element("vaadin-markdown", configurator);
    }

    /** Add a {@code <vaadin-message-list>} element. */
    default C messageList(Consumer<LitElement> configurator) {
        return element("vaadin-message-list", configurator);
    }

    // -- Disclosure and containers -----------------------------------

    /** Add a {@code <vaadin-details>} element. */
    default C details(Consumer<LitElement> configurator) {
        return element("vaadin-details", configurator);
    }

    /** Add a {@code <vaadin-details-summary>} element. */
    default C detailsSummary(Consumer<LitElement> configurator) {
        return element("vaadin-details-summary", configurator);
    }

    /** Add a {@code <vaadin-accordion>} element. */
    default C accordion(Consumer<LitElement> configurator) {
        return element("vaadin-accordion", configurator);
    }

    /** Add a {@code <vaadin-accordion-panel>} element. */
    default C accordionPanel(Consumer<LitElement> configurator) {
        return element("vaadin-accordion-panel", configurator);
    }

    /** Add a {@code <vaadin-accordion-heading>} element. */
    default C accordionHeading(Consumer<LitElement> configurator) {
        return element("vaadin-accordion-heading", configurator);
    }

    /** Add a {@code <vaadin-scroller>} element. */
    default C scroller(Consumer<LitElement> configurator) {
        return element("vaadin-scroller", configurator);
    }

    /** Add a {@code <vaadin-split-layout>} element. */
    default C splitLayout(Consumer<LitElement> configurator) {
        return element("vaadin-split-layout", configurator);
    }

    /** Add a {@code <vaadin-form-layout>} element. */
    default C formLayout(Consumer<LitElement> configurator) {
        return element("vaadin-form-layout", configurator);
    }

    /** Add a {@code <vaadin-form-row>} element. */
    default C formRow(Consumer<LitElement> configurator) {
        return element("vaadin-form-row", configurator);
    }

    /** Add a {@code <vaadin-form-item>} element. */
    default C formItem(Consumer<LitElement> configurator) {
        return element("vaadin-form-item", configurator);
    }

    // -- Navigation and menus ----------------------------------------

    /** Add a {@code <a>} element. */
    default C link(Consumer<LitElement> configurator) {
        return element("a", configurator);
    }

    /** Add a {@code <vaadin-breadcrumbs>} element. */
    default C breadcrumbs(Consumer<LitElement> configurator) {
        return element("vaadin-breadcrumbs", configurator);
    }

    /** Add a {@code <vaadin-breadcrumbs-item>} element. */
    default C breadcrumbsItem(Consumer<LitElement> configurator) {
        return element("vaadin-breadcrumbs-item", configurator);
    }

    /** Add a {@code <vaadin-tabs>} element. */
    default C tabs(Consumer<LitElement> configurator) {
        return element("vaadin-tabs", configurator);
    }

    /** Add a {@code <vaadin-tab>} element. */
    default C tab(Consumer<LitElement> configurator) {
        return element("vaadin-tab", configurator);
    }

    /** Add a {@code <vaadin-tabsheet>} element. */
    default C tabSheet(Consumer<LitElement> configurator) {
        return element("vaadin-tabsheet", configurator);
    }

    /** Add a {@code <vaadin-side-nav>} element. */
    default C sideNav(Consumer<LitElement> configurator) {
        return element("vaadin-side-nav", configurator);
    }

    /** Add a {@code <vaadin-side-nav-item>} element. */
    default C sideNavItem(Consumer<LitElement> configurator) {
        return element("vaadin-side-nav-item", configurator);
    }

    /** Add a {@code <vaadin-menu-bar>} element. */
    default C menuBar(Consumer<LitElement> configurator) {
        return element("vaadin-menu-bar", configurator);
    }

    /** Add a {@code <vaadin-list-box>} element. */
    default C listBox(Consumer<LitElement> configurator) {
        return element("vaadin-list-box", configurator);
    }

    /** Add a {@code <vaadin-item>} element. */
    default C listItem(Consumer<LitElement> configurator) {
        return element("vaadin-item", configurator);
    }

    // -- Input fields ------------------------------------------------

    /** Add a {@code <vaadin-text-field>} element. */
    default C textField(Consumer<LitElement> configurator) {
        return element("vaadin-text-field", configurator);
    }

    /** Add a {@code <vaadin-text-area>} element. */
    default C textArea(Consumer<LitElement> configurator) {
        return element("vaadin-text-area", configurator);
    }

    /** Add a {@code <vaadin-email-field>} element. */
    default C emailField(Consumer<LitElement> configurator) {
        return element("vaadin-email-field", configurator);
    }

    /** Add a {@code <vaadin-password-field>} element. */
    default C passwordField(Consumer<LitElement> configurator) {
        return element("vaadin-password-field", configurator);
    }

    /** Add a {@code <vaadin-number-field>} element. */
    default C numberField(Consumer<LitElement> configurator) {
        return element("vaadin-number-field", configurator);
    }

    /** Add a {@code <vaadin-integer-field>} element. */
    default C integerField(Consumer<LitElement> configurator) {
        return element("vaadin-integer-field", configurator);
    }

    /** Add a {@code <vaadin-date-picker>} element. */
    default C datePicker(Consumer<LitElement> configurator) {
        return element("vaadin-date-picker", configurator);
    }

    /** Add a {@code <vaadin-time-picker>} element. */
    default C timePicker(Consumer<LitElement> configurator) {
        return element("vaadin-time-picker", configurator);
    }

    /** Add a {@code <vaadin-date-time-picker>} element. */
    default C dateTimePicker(Consumer<LitElement> configurator) {
        return element("vaadin-date-time-picker", configurator);
    }

    /** Add a {@code <vaadin-select>} element. */
    default C select(Consumer<LitElement> configurator) {
        return element("vaadin-select", configurator);
    }

    /** Add a {@code <vaadin-combo-box>} element. */
    default C comboBox(Consumer<LitElement> configurator) {
        return element("vaadin-combo-box", configurator);
    }

    /** Add a {@code <vaadin-multi-select-combo-box>} element. */
    default C multiSelectComboBox(Consumer<LitElement> configurator) {
        return element("vaadin-multi-select-combo-box", configurator);
    }

    /** Add a {@code <vaadin-checkbox>} element. */
    default C checkboxField(Consumer<LitElement> configurator) {
        return element("vaadin-checkbox", configurator);
    }

    /** Add a {@code <vaadin-checkbox-group>} element. */
    default C checkboxGroup(Consumer<LitElement> configurator) {
        return element("vaadin-checkbox-group", configurator);
    }

    /** Add a {@code <vaadin-radio-button>} element. */
    default C radioButton(Consumer<LitElement> configurator) {
        return element("vaadin-radio-button", configurator);
    }

    /** Add a {@code <vaadin-radio-group>} element. */
    default C radioGroup(Consumer<LitElement> configurator) {
        return element("vaadin-radio-group", configurator);
    }

    /** Add a {@code <vaadin-switch>} element. */
    default C switchField(Consumer<LitElement> configurator) {
        return element("vaadin-switch", configurator);
    }

    /** Add a {@code <vaadin-slider>} element. */
    default C slider(Consumer<LitElement> configurator) {
        return element("vaadin-slider", configurator);
    }

    /** Add a {@code <vaadin-range-slider>} element. */
    default C rangeSlider(Consumer<LitElement> configurator) {
        return element("vaadin-range-slider", configurator);
    }

    /** Add a {@code <vaadin-custom-field>} element. */
    default C customField(Consumer<LitElement> configurator) {
        return element("vaadin-custom-field", configurator);
    }

    /** Add a {@code <vaadin-message-input>} element. */
    default C messageInput(Consumer<LitElement> configurator) {
        return element("vaadin-message-input", configurator);
    }
}
