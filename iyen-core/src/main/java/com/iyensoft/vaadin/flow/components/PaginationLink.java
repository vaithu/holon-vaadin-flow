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

import java.text.MessageFormat;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * A clickable page-number button inside a {@link PaginationItem}.
 *
 * <p>Renders as:</p>
 * <pre>
 * &lt;div class="pagination__link [pagination__link--active]"
 *      aria-label="Go to page N" [aria-current="page"]&gt;
 *   &lt;span&gt;N&lt;/span&gt;
 * &lt;/div&gt;
 * </pre>
 *
 * <p>Mirrors the shadcn/ui {@code PaginationLink} element.</p>
 *
 * @see PaginationItem
 */
@StyleSheet("context://pagination.css")
public class PaginationLink extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int page;
    private boolean active;

    // -----------------------------------------------------------------------
    // Constructor
    // -----------------------------------------------------------------------

    /**
     * Creates a page-number link.
     *
     * @param page   the 1-based page number to display
     * @param active {@code true} if this link represents the current page
     */
    public PaginationLink(int page, boolean active) {
        this.page = page;
        this.active = active;

        addClassName(CssClasses.CLASS_PAGINATION_LINK);
        getElement().setAttribute("role", "button");
        // Use MessageFormat.format() so the page number is substituted even when no
        // LocalizationContext is configured (LocalizationProvider returns the default
        // message template as-is; MessageFormat substitutes {0} with the actual number).
        String ariaTemplate = LocalizationProvider.localize("Go to page {0}", "pagination.page_aria");
        getElement().setAttribute("aria-label", MessageFormat.format(ariaTemplate, page));
        getElement().setAttribute("tabindex", "0");
        getElement().addEventListener("keydown", event ->
                com.vaadin.flow.component.ComponentUtil.fireEvent(this,
                        new com.vaadin.flow.component.ClickEvent<>(this, true,
                                0, 0, 0, 0, 1, 0, false, false, false, false)))
                .setFilter("event.target === element && !element.hasAttribute('aria-disabled') "
                        + "&& (event.key === 'Enter' || event.key === ' ')")
                .addEventData("event.preventDefault()");

        if (active) {
            addClassName(CssClasses.CLASS_PAGINATION_LINK_ACTIVE);
            getElement().setAttribute("aria-current", "page");
        }

        Span label = Components.span().text(String.valueOf(page)).styleName(CssClasses.CLASS_PAGINATION_LINK_LABEL).build();
        add(label);
    }

    // -----------------------------------------------------------------------
    // State
    // -----------------------------------------------------------------------

    /** Returns the 1-based page number this link navigates to. */
    public int getPage() {
        return page;
    }

    /** Returns {@code true} if this link represents the currently active page. */
    public boolean isActive() {
        return active;
    }

    /**
     * Marks this link as disabled (non-navigable), adding
     * {@code pagination__link--disabled} and {@code aria-disabled="true"}.
     *
     * @param disabled {@code true} to disable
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
