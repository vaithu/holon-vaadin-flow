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
package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.builders.LitElement;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Default {@link LitElement}. A {@code null} tag renders the children only.
 */
final class LitElementImpl implements LitElement {

    private static final Pattern BINDING = Pattern.compile("\\$\\{(?:item|index|each)(?:\\.[A-Za-z_][A-Za-z0-9_]*)*}");
    private static final Pattern PATH = Pattern.compile("(?:item|index|each)(?:\\.[A-Za-z_][A-Za-z0-9_]*)*");
    private static final Pattern TAG = Pattern.compile("[a-z][a-z0-9-]*");
    private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_:-]*");
    private static final Pattern FUNCTION = Pattern.compile("[A-Za-z][A-Za-z0-9]*");
    private static final Pattern EVENT_PATH = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)*");

    private static final Set<String> CHECKABLE = Set.of("vaadin-checkbox", "vaadin-radio-button", "vaadin-switch");

    private static final Set<String> INTERACTIVE = Set.of("a", "vaadin-button", "vaadin-checkbox",
            "vaadin-radio-button", "vaadin-switch", "vaadin-checkbox-group", "vaadin-radio-group",
            "vaadin-text-field", "vaadin-text-area", "vaadin-email-field", "vaadin-password-field",
            "vaadin-number-field", "vaadin-integer-field", "vaadin-date-picker", "vaadin-time-picker",
            "vaadin-date-time-picker", "vaadin-select", "vaadin-combo-box", "vaadin-multi-select-combo-box",
            "vaadin-slider", "vaadin-range-slider", "vaadin-custom-field", "vaadin-message-input",
            "vaadin-menu-bar", "vaadin-tabs", "vaadin-details", "vaadin-accordion", "vaadin-side-nav",
            "vaadin-breadcrumbs", "vaadin-list-box");

    private final String tag;
    private final Map<String, String> attrs = new LinkedHashMap<>();
    private final List<String> children = new ArrayList<>();

    private LitElementImpl(String tag) {
        this.tag = tag;
    }

    // ── Rendering entry points ──────────────────────────────────────────────

    static String render(String tag, Consumer<LitElement> configurator) {
        require(TAG, tag, "tag name");
        var element = new LitElementImpl(tag);
        configurator.accept(element);
        return element.render();
    }

    static String fragment(Consumer<LitElement> configurator) {
        var element = new LitElementImpl(null);
        configurator.accept(element);
        return element.render();
    }

    static String when0(String condition, Consumer<LitElement> content) {
        return "${" + path(condition) + " ? html`" + fragment(content) + "` : ''}";
    }

    static String forEach0(String listPath, Consumer<LitElement> content) {
        return "${(" + path(listPath) + " || []).map((each) => html`" + fragment(content) + "`)}";
    }

    private String render() {
        if (tag == null) {
            return String.join("", children);
        }
        var sb = new StringBuilder("<").append(tag);
        attrs.forEach((k, v) -> sb.append(' ').append(k).append("=\"").append(v).append('"'));
        if (INTERACTIVE.contains(tag) && !attrs.containsKey("@click")) {
            // Link clicks must still bubble up to the document, where the client router handles them
            sb.append(" @click=\"${(e) => { if (!e.composedPath().some((n) => n.localName === 'a')) "
                    + "e.stopPropagation(); }}\"");
        }
        sb.append('>');
        children.forEach(sb::append);
        return sb.append("</").append(tag).append('>').toString();
    }

    // ── Validation and escaping ─────────────────────────────────────────────

    private static String require(Pattern pattern, String value, String what) {
        if (value == null || !pattern.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid " + what + ": " + value);
        }
        return value;
    }

    /** Accepts {@code item.x} or {@code ${item.x}}, returns {@code item.x}. */
    private static String path(String binding) {
        String p = binding != null && binding.startsWith("${") && binding.endsWith("}")
                ? binding.substring(2, binding.length() - 1) : binding;
        return require(PATH, p, "binding");
    }

    /** Escapes everything except the supported bindings. */
    static String escape(String value) {
        if (value == null) {
            return "";
        }
        var sb = new StringBuilder();
        Matcher m = BINDING.matcher(value);
        int from = 0;
        while (m.find()) {
            escapeLiteral(sb, value, from, m.start());
            sb.append(m.group());
            from = m.end();
        }
        escapeLiteral(sb, value, from, value.length());
        return sb.toString();
    }

    private static void escapeLiteral(StringBuilder sb, String s, int from, int to) {
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&', '<', '>', '"', '\'', '`', '$', '\\' -> sb.append("&#").append((int) c).append(';');
                default -> sb.append(c);
            }
        }
    }

    // ── LitElement ──────────────────────────────────────────────────────────

    @Override
    public LitElement element(String childTag, Consumer<LitElement> configurator) {
        children.add(render(childTag, configurator));
        return this;
    }

    @Override
    public LitElement horizontalLayout(Consumer<LitElement> configurator) {
        return layout(FlexDirection.ROW, configurator);
    }

    @Override
    public LitElement verticalLayout(Consumer<LitElement> configurator) {
        return layout(FlexDirection.COLUMN, configurator);
    }

    private LitElement layout(FlexDirection direction, Consumer<LitElement> configurator) {
        var child = new LitElementImpl("div");
        configurator.accept(child);
        String classes = Display.FLEX.getClassName() + " " + direction.getClassName();
        String customClasses = child.attrs.get("class");
        child.attrs.put("class", classes + (customClasses == null ? "" : " " + customClasses));
        children.add(child.render());
        return this;
    }

    @Override
    public LitElement when(String condition, Consumer<LitElement> content) {
        children.add(when0(condition, content));
        return this;
    }

    @Override
    public LitElement forEach(String listPath, Consumer<LitElement> content) {
        children.add(forEach0(listPath, content));
        return this;
    }

    @Override
    public LitElement text(String textOrBinding) {
        children.add(escape(textOrBinding));
        return this;
    }

    @Override
    public LitElement html(String rawTemplate) {
        children.add(rawTemplate);
        return this;
    }

    @Override
    public LitElement attribute(String name, String value) {
        require(NAME, name, "attribute name");
        if (name.regionMatches(true, 0, "on", 0, 2)) {
            throw new IllegalArgumentException("Use on(event, function) instead of attribute " + name);
        }
        if (name.equalsIgnoreCase("href") && value != null && BINDING.matcher(value).find()) {
            // Build the URL as a JS expression so that its scheme can be checked in the browser
            var js = new StringBuilder("''");
            Matcher m = BINDING.matcher(value);
            int from = 0;
            while (m.find()) {
                js.append(" + ").append(jsString(value.substring(from, m.start())))
                        .append(" + (").append(path(m.group())).append(" ?? '')");
                from = m.end();
            }
            js.append(" + ").append(jsString(value.substring(from)));
            attrs.put(name, "${((u) => !/^[^/?#]*:/.test(u) || /^(https?|mailto|tel):/i.test(u) ? u : '#')("
                    + js + ")}");
        } else if (name.equalsIgnoreCase("href") && value != null
                && value.matches("(?s)^[^/?#]*:.*") && !value.matches("(?is)^(https?|mailto|tel):.*")) {
            attrs.put(name, "#");
        } else {
            attrs.put(name, escape(value));
        }
        return this;
    }

    private static String jsString(String s) {
        var sb = new StringBuilder("'");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c) || "/?#=&.-_:%+".indexOf(c) >= 0) {
                sb.append(c);
            } else {
                sb.append(String.format("\\u%04x", (int) c));
            }
        }
        return sb.append('\'').toString();
    }

    @Override
    public LitElement property(String name, String binding) {
        require(NAME, name, "property name");
        attrs.put("." + name, "${live(" + path(binding) + ")}");
        return this;
    }

    @Override
    public LitElement flag(String name, String binding) {
        require(NAME, name, "attribute name");
        attrs.put("?" + name, "${" + path(binding) + "}");
        return this;
    }

    @Override
    public LitElement value(String valueOrBinding) {
        if (valueOrBinding != null && BINDING.matcher(valueOrBinding).matches()) {
            return property("value", valueOrBinding);
        }
        return attribute("value", valueOrBinding);
    }

    @Override
    public LitElement on(String event, String functionName) {
        require(NAME, event, "event name");
        require(FUNCTION, functionName, "function name");
        attrs.put("@" + event, "${(e) => { e.stopPropagation(); " + functionName + "(); }}");
        return this;
    }

    @Override
    public LitElement on(String event, String functionName, String eventPath) {
        require(NAME, event, "event name");
        require(FUNCTION, functionName, "function name");
        require(EVENT_PATH, eventPath, "event path");
        attrs.put("@" + event, "${(e) => { e.stopPropagation(); " + functionName + "(e." + eventPath + "); }}");
        return this;
    }

    @Override
    public LitElement onValueChange(String functionName) {
        require(FUNCTION, functionName, "function name");
        String property = CHECKABLE.contains(tag) ? "checked" : "value";
        // Deferred: group components update their value after the change event of a child
        attrs.put("@change", "${(e) => { e.stopPropagation(); const el = e.currentTarget; "
                + "setTimeout(() => " + functionName + "(el." + property + ")); }}");
        return this;
    }
}
