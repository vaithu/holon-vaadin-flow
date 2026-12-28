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
import java.io.Serial;

import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * The "Previous page" control inside a {@link PaginationItem}.
 *
 * <p>Renders as:</p>
 * <pre>
 * &lt;div class="pagination__previous [pagination__link--disabled]"
 *      aria-label="Go to previous page"&gt;
 *   &lt;vaadin-icon class="pagination__nav-icon" src="assets/lucide/chevron-left.svg"&gt;&lt;/vaadin-icon&gt;
 *   &lt;span class="pagination__nav-label"&gt;Previous&lt;/span&gt;
 * &lt;/div&gt;
 * </pre>
 *
 * <p>Mirrors the shadcn/ui {@code PaginationPrevious} element.</p>
 *
 * @see PaginationItem
 * @see PaginationNext
 */
@StyleSheet("context://pagination.css")
public class PaginationPrevious extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the previous-page control with a chevron-left icon and "Previous" label.
     */
    public PaginationPrevious() {
        addClassName(CssClasses.CLASS_PAGINATION_PREVIOUS);
        getElement().setAttribute("role", "button");
        getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Go to previous page", "pagination.previous_aria"));
        getElement().setAttribute("tabindex", "0");
        getElement().addEventListener("keydown", event ->
                com.vaadin.flow.component.ComponentUtil.fireEvent(this,
                        new com.vaadin.flow.component.ClickEvent<>(this, true,
                                0, 0, 0, 0, 1, 0, false, false, false, false)))
                .setFilter("event.target === element && !element.hasAttribute('aria-disabled') "
                        + "&& (event.key === 'Enter' || event.key === ' ')")
                .addEventData("event.preventDefault()");

        SvgIcon chevron = LucideIcon.CHEVRON_LEFT.create();
        chevron.addClassName(CssClasses.CLASS_PAGINATION_NAV_ICON);
        chevron.getElement().setAttribute("aria-hidden", "true");
        add(chevron);

        Span label = Components.span()
                .text(LocalizationProvider.localize("Previous", "pagination.previous_label"))
                .styleName(CssClasses.CLASS_PAGINATION_NAV_LABEL).build();
        add(label);
    }

    /**
     * Enables or disables this control.
     *
     * @param disabled {@code true} to content the disabled class and {@code aria-disabled}
     */
    public void setDisabled(boolean disabled) {
        if (disabled) {
            addClassName(CssClasses.CLASS_PAGINATION_LINK_DISABLED);
            getElement().setAttribute("aria-disabled", "true");
            getElement().setAttribute("tabindex", "-1");
        } else {
            removeClassName(CssClasses.CLASS_PAGINATION_LINK_DISABLED);
            getElement().removeAttribute("aria-disabled");
            getElement().setAttribute("tabindex", "0");
        }
    }
}
