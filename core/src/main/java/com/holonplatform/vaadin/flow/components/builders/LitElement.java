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

import com.holonplatform.vaadin.flow.util.LucideIcon;

import java.util.function.Consumer;

/**
 * Configurator of a generic template element.
 *
 * <p>Unlike the older element configurators, static strings given here are escaped. Only the simple
 * bindings {@code ${item.x}}, {@code ${index}} and {@code ${each.x}} are evaluated. For any other
 * expression use {@link #html(String)} with trusted content.
 *
 * <p>Clicks on interactive elements do not propagate to a clickable cell or row. Link clicks are the
 * exception: they propagate, so that client side navigation works.
 *
 * @since 12.0.1
 */
public interface LitElement extends LitComponents<LitElement> {

    // -- Content ---------------------------------------------------------

    LitElement text(String textOrBinding);

    /** Add raw Lit template markup. Not escaped: never pass user or tenant data. */
    LitElement html(String rawTemplate);

    // -- Attributes and properties ---------------------------------------

    LitElement attribute(String name, String value);

    /** Bind a DOM property, for example {@code property("items", "${item.options}")}. */
    LitElement property(String name, String binding);

    /** Bind a boolean attribute, present when the bound value is truthy. */
    LitElement flag(String name, String binding);

    default LitElement className(String className) { return attribute("class", className); }
    default LitElement style(String style)         { return attribute("style", style); }
    default LitElement theme(String theme)         { return attribute("theme", theme); }
    default LitElement slot(String slot)           { return attribute("slot", slot); }
    default LitElement label(String label)         { return attribute("label", label); }
    default LitElement placeholder(String text)    { return attribute("placeholder", text); }
    default LitElement ariaLabel(String label)     { return attribute("aria-label", label); }

    /** Link target. A bound URL with a scheme other than http(s), mailto or tel renders as {@code #}. */
    default LitElement href(String urlOrBinding)   { return attribute("href", urlOrBinding); }

    /** Value of a field. A binding is set as a live property, so recycled rows stay in sync. */
    LitElement value(String valueOrBinding);

    /** Checked state of a checkbox, radio button or switch. */
    default LitElement checked(String booleanBinding)  { return property("checked", booleanBinding); }
    /** Items of a select, combo box, menu bar, avatar group or message list. */
    default LitElement items(String listBinding)       { return property("items", listBinding); }
    default LitElement disabled(String booleanBinding) { return flag("disabled", booleanBinding); }
    default LitElement readOnly()                      { return attribute("readonly", ""); }

    // -- Events ----------------------------------------------------------

    /** Call a function registered with {@code withFunction} on the given DOM event. */
    LitElement on(String event, String functionName);

    /**
     * Call a function registered with {@code withValueFunction}, sending a value read from the
     * event, for example {@code on("submit", "send", "detail.value")}.
     */
    LitElement on(String event, String functionName, String eventPath);

    default LitElement onClick(String functionName) { return on("click", functionName); }

    /**
     * When the user changes the value, call a function registered with {@code withValueFunction}.
     * Checkboxes and switches send {@code true} or {@code false}; multiple values arrive as JSON.
     */
    LitElement onValueChange(String functionName);

    // -- Common children -------------------------------------------------

    /** Tooltip for components that have a tooltip slot, such as buttons, avatars and fields. */
    default LitElement tooltip(String text) {
        return element("vaadin-tooltip", t -> t.slot("tooltip").attribute("text", text));
    }

    default LitElement icon(String iconName) {
        return element("vaadin-icon", i -> i.attribute("icon", iconName));
    }

    default LitElement icon(LucideIcon icon) {
        return element("vaadin-icon", i -> i.attribute("src", icon.path()));
    }

    default LitElement prefixIcon(String iconName) {
        return element("vaadin-icon", i -> i.attribute("icon", iconName).slot("prefix"));
    }

    default LitElement prefixIcon(LucideIcon icon) {
        return element("vaadin-icon", i -> i.attribute("src", icon.path()).slot("prefix"));
    }
    default LitElement span(Consumer<LitElement> c)             { return element("span", c); }
    default LitElement div(Consumer<LitElement> c)              { return element("div", c); }
    default LitElement avatar(Consumer<LitElement> c)           { return element("vaadin-avatar", c); }
    default LitElement button(Consumer<LitElement> c)           { return element("vaadin-button", c); }
    default LitElement progressBar(Consumer<LitElement> c)      { return element("vaadin-progress-bar", c); }
    default LitElement horizontalLayout(Consumer<LitElement> c) { return element("vaadin-horizontal-layout", c); }
    default LitElement verticalLayout(Consumer<LitElement> c)   { return element("vaadin-vertical-layout", c); }
}
