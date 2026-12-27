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
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * The "Previous slide" navigation button inside a {@link Carousel}.
 *
 * <p>Renders as:</p>
 * <pre>
 * &lt;div class="carousel__previous [carousel__button--disabled]"
 *      aria-label="Previous slide" role="button" tabindex="0"&gt;
 *   &lt;vaadin-icon class="carousel__button-icon" src="assets/lucide/chevron-left.svg"&gt;&lt;/vaadin-icon&gt;
 * &lt;/div&gt;
 * </pre>
 *
 * @see Carousel
 * @see CarouselNext
 */
@StyleSheet("context://carousel.css")
public class CarouselPrevious extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // -----------------------------------------------------------------------
    // Constructor
    // -----------------------------------------------------------------------

    /**
     * Creates the previous-slide button with a chevron-left icon.
     */
    public CarouselPrevious() {
        addClassName(CssClasses.CLASS_CAROUSEL_PREVIOUS);
        getElement().setAttribute("role", "button");
        getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Previous slide", "carousel.previous_aria"));
        getElement().setAttribute("tabindex", "0");
        getElement().addEventListener("keydown", event ->
                com.vaadin.flow.component.ComponentUtil.fireEvent(this,
                        new com.vaadin.flow.component.ClickEvent<>(this, true,
                                0, 0, 0, 0, 1, 0, false, false, false, false)))
                .setFilter("event.target === element && (event.key === 'Enter' || event.key === ' ')")
                .addEventData("event.preventDefault()");

        SvgIcon icon = LucideIcon.CHEVRON_LEFT.create();
        icon.addClassName(CssClasses.CLASS_CAROUSEL_BUTTON_ICON);
        add(icon);
    }

    // -----------------------------------------------------------------------
    // Disabled state
    // -----------------------------------------------------------------------

    /**
     * Toggles the disabled appearance and keyboard accessibility of this button.
     *
     * @param disabled {@code true} to disable
     */
    public void setDisabled(boolean disabled) {
        if (disabled) {
            addClassName(CssClasses.CLASS_CAROUSEL_BUTTON_DISABLED);
            getElement().setAttribute("aria-disabled", "true");
            getElement().setAttribute("tabindex", "-1");
        } else {
            removeClassName(CssClasses.CLASS_CAROUSEL_BUTTON_DISABLED);
            getElement().removeAttribute("aria-disabled");
            getElement().setAttribute("tabindex", "0");
        }
    }
}
