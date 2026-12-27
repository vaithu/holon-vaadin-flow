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

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LitElement;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.ValueProvider;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Default implementation of {@link LitRendererBuilder}.
 *
 * <p>Accumulates template fragments and property/function bindings,
 * then produces a {@link LitRenderer} on {@link #build()}.
 *
 * @param <T> the item type
 * @since 10.0.0
 */
public class DefaultLitRendererBuilder<T> implements LitRendererBuilder<T> {

    static String iconAttributes(String source) {
        if (source == null) {
            return "";
        }
        String attribute = source.startsWith("${") || source.matches("[\\w-]+:[\\w-]+") ? "icon" : "src";
        return " " + attribute + "=\"" + LitElementImpl.escape(source) + "\"";
    }

    static String dynamicIcon(String property, String className) {
        String value = "item." + property;
        String isIconName = "/^[\\w-]+:[\\w-]+$/.test(" + value + ")";
        String tag = "<vaadin-icon class=\"" + className + "\"";
        return "${" + isIconName + " ? html`" + tag + " .icon=\"${" + value + "}\"></vaadin-icon>`"
                + " : html`" + tag + " .src=\"${" + value + " || ''}\"></vaadin-icon>`}";
    }

    private final List<String>                                    fragments  = new ArrayList<>();
    private final Map<String, ValueProvider<T, ?>>                properties = new LinkedHashMap<>();
    private final Map<String, SerializableBiConsumer<T, String>>  functions  = new LinkedHashMap<>();
    private final Set<String>                                     styleSheets = new LinkedHashSet<>();

    private final Map<String, SerializableBiConsumer<T, String>>  valueFunctions = new LinkedHashMap<>();

    @Override
    public LitRendererBuilder<T> element(String tag, Consumer<LitElement> configurator) {
        fragments.add(LitElementImpl.render(tag, configurator));
        return this;
    }

    @Override
    public LitRendererBuilder<T> when(String condition, Consumer<LitElement> content) {
        fragments.add(LitElementImpl.when0(condition, content));
        return this;
    }

    @Override
    public LitRendererBuilder<T> forEach(String listPath, Consumer<LitElement> content) {
        fragments.add(LitElementImpl.forEach0(listPath, content));
        return this;
    }

    @Override
    public LitRendererBuilder<T> withValueFunction(String name, SerializableBiConsumer<T, String> handler) {
        valueFunctions.put(name, handler);
        return this;
    }

    @Override
    public LitRendererBuilder<T> span(Consumer<SpanElement> configurator) {
        var el = new SpanElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> div(Consumer<DivElement> configurator) {
        var el = new DivElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> horizontalLayout(Consumer<LayoutElement> configurator) {
        var el = new LayoutElementImpl(FlexDirection.ROW);
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> verticalLayout(Consumer<LayoutElement> configurator) {
        var el = new LayoutElementImpl(FlexDirection.COLUMN);
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> avatar(Consumer<AvatarElement> configurator) {
        var el = new AvatarElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> vaadinButton(Consumer<ButtonElement> configurator) {
        var el = new ButtonElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> icon(Consumer<IconElement> configurator) {
        var el = new IconElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> checkbox(Consumer<CheckboxElement> configurator) {
        var el = new CheckboxElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> img(Consumer<ImgElement> configurator) {
        var el = new ImgElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> progressBar(Consumer<ProgressBarElement> configurator) {
        var el = new ProgressBarElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> actionMenu(Consumer<ActionMenuElement> configurator) {
        var el = new ActionMenuElementImpl();
        configurator.accept(el);
        fragments.add(el.render());
        return this;
    }

    @Override
    public LitRendererBuilder<T> html(String rawTemplate) {
        fragments.add(rawTemplate);
        return this;
    }

    @Override
    public LitRendererBuilder<T> withProperty(String name, ValueProvider<T, ?> provider) {
        properties.put(name, provider);
        return this;
    }

    @Override
    public LitRendererBuilder<T> withFunction(String name, SerializableBiConsumer<T, String> handler) {
        functions.put(name, handler);
        return this;
    }

    @Override
    public LitRendererBuilder<T> styleSheet(String... cssFileNames) {
        if (cssFileNames != null) {
            styleSheets.addAll(Arrays.asList(cssFileNames));
        }
        return this;
    }

    /**
     * Class tokens of the library mapped to the stylesheet that defines them. Every module of the library may add a
     * {@value #STYLESHEETS_RESOURCE} file ({@code class-token=stylesheet.css} per line).
     */
    private static final String STYLESHEETS_RESOURCE = "META-INF/holon/lit-renderer-stylesheets.properties";

    private static Map<String, String> librarySheets;

    private static synchronized Map<String, String> librarySheets() {
        if (librarySheets == null) {
            Map<String, String> sheets = new LinkedHashMap<>();
            try {
                Enumeration<URL> urls = DefaultLitRendererBuilder.class.getClassLoader()
                        .getResources(STYLESHEETS_RESOURCE);
                while (urls.hasMoreElements()) {
                    Properties properties = new Properties();
                    try (InputStream in = urls.nextElement().openStream()) {
                        properties.load(in);
                    }
                    properties.forEach((token, css) -> sheets.put(String.valueOf(token), String.valueOf(css)));
                }
            } catch (IOException e) {
                // Explicit styleSheet(...) calls remain available if the registry cannot be read.
            }
            librarySheets = sheets;
        }
        return librarySheets;
    }

    @Override
    public LitRenderer<T> build() {
        String template = String.join("", fragments);
        Set<String> needed = new LinkedHashSet<>(styleSheets);
        librarySheets().forEach((token, css) -> {
            if (template.contains(token)) {
                needed.add(css);
            }
        });
        if (!needed.isEmpty()) {
            StyleSheetSupport.require(needed.toArray(new String[0]));
        }
        LitRenderer<T> renderer = LitRenderer.of(template);
        properties.forEach(renderer::withProperty);
        // Use the unambiguous SerializableConsumer overload to avoid requiring jackson-databind
        // on the compile classpath. LitRenderer function handlers in this builder receive the
        // clicked item — client-side args are not forwarded (pass "" as the string arg).
        functions.forEach((name, fn) ->
                renderer.withFunction(name, (SerializableConsumer<T>) item -> fn.accept(item, "")));
        LitValueFunctions.register(renderer, valueFunctions);
        return renderer;
    }

    // ═══════════════════════════════════════════════════════════════════════
    //  Base element
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Base for all element impls.  Uses a self-typed generic so that
     * {@code className()}/{@code style()}/{@code attribute()} return the
     * concrete subtype — satisfying each interface's covariant return type
     * contract without needing per-subclass override methods.
     */
    private static abstract class AbstractElementImpl<E extends AbstractElementImpl<E>> {
        protected final Map<String, String> attrs = new LinkedHashMap<>();
        protected String cssClass;
        protected String customProperties;

        @SuppressWarnings("unchecked")
        protected E self() { return (E) this; }

        public E className(String className)            { this.cssClass     = className;   return self(); }
        public E style(String customProperties) {
            this.customProperties = requireCustomProperties(customProperties);
            return self();
        }
        public E attribute(String name, String value)   { attrs.put(name, value);          return self(); }

        protected String classes() {
            return cssClass;
        }

        protected void appendCommonAttrs(StringBuilder sb) {
            if (classes() != null) sb.append(" class=\"").append(classes()).append("\"");
            if (customProperties != null) sb.append(" style=\"").append(customProperties).append("\"");
            attrs.forEach((k, v) -> sb.append(' ').append(k).append("=\"").append(v).append("\""));
        }

        private static String requireCustomProperties(String declarations) {
            Objects.requireNonNull(declarations, "CSS custom properties must not be null");
            for (String declaration : declarations.split(";")) {
                String trimmed = declaration.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                int separator = trimmed.indexOf(':');
                if (separator < 3 || !trimmed.substring(0, separator).trim().startsWith("--")) {
                    throw new IllegalArgumentException(
                            "Lit renderer styles must contain CSS custom properties only");
                }
            }
            return declarations;
        }
    }

    // ── SpanElement ─────────────────────────────────────────────────────────

    private static class SpanElementImpl
            extends AbstractElementImpl<SpanElementImpl>
            implements SpanElement {

        private String text;

        @Override public SpanElement text(String textOrBinding) { this.text = textOrBinding; return this; }

        String render() {
            var sb = new StringBuilder("<span");
            appendCommonAttrs(sb);
            sb.append('>');
            if (text != null) sb.append(text);
            return sb.append("</span>").toString();
        }
    }

    // ── DivElement ──────────────────────────────────────────────────────────

    static class DivElementImpl
            extends AbstractElementImpl<DivElementImpl>
            implements DivElement {

        private String text;
        private final List<String> children = new ArrayList<>();

        @Override public DivElement text(String textOrBinding) { this.text = textOrBinding; return this; }

        @Override
        public DivElement element(String tag, Consumer<LitElement> c) {
            children.add(LitElementImpl.render(tag, c)); return this;
        }

        @Override
        public DivElement when(String condition, Consumer<LitElement> c) {
            children.add(LitElementImpl.when0(condition, c)); return this;
        }

        @Override
        public DivElement forEach(String listPath, Consumer<LitElement> c) {
            children.add(LitElementImpl.forEach0(listPath, c)); return this;
        }

        @Override
        public DivElement horizontalLayout(Consumer<LayoutElement> c) {
            var el = new LayoutElementImpl(FlexDirection.ROW); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement verticalLayout(Consumer<LayoutElement> c) {
            var el = new LayoutElementImpl(FlexDirection.COLUMN); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement avatar(Consumer<AvatarElement> c) {
            var el = new AvatarElementImpl(); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement vaadinButton(Consumer<ButtonElement> c) {
            var el = new ButtonElementImpl(); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement checkbox(Consumer<CheckboxElement> c) {
            var el = new CheckboxElementImpl(); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement progressBar(Consumer<ProgressBarElement> c) {
            var el = new ProgressBarElementImpl(); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement actionMenu(Consumer<ActionMenuElement> c) {
            var el = new ActionMenuElementImpl(); c.accept(el); children.add(el.render()); return this;
        }


        @Override
        public DivElement span(Consumer<SpanElement> configurator) {
            var el = new SpanElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement div(Consumer<DivElement> configurator) {
            var el = new DivElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement img(Consumer<ImgElement> configurator) {
            var el = new ImgElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement icon(Consumer<IconElement> configurator) {
            var el = new IconElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public DivElement html(String rawHtml) { children.add(rawHtml); return this; }

        String render() {
            var sb = new StringBuilder("<div");
            appendCommonAttrs(sb);
            sb.append('>');
            if (text != null) sb.append(text);
            children.forEach(sb::append);
            return sb.append("</div>").toString();
        }
    }

    // ── LayoutElement ───────────────────────────────────────────────────────

    private static class LayoutElementImpl
            extends AbstractElementImpl<LayoutElementImpl>
            implements LayoutElement {

        private final FlexDirection direction;
        private Gap gap;
        private final List<String> children = new ArrayList<>();

        LayoutElementImpl(FlexDirection direction) { this.direction = direction; }

        @Override public LayoutElement gap(Gap gap) { this.gap = Objects.requireNonNull(gap); return this; }

        @Override
        protected String classes() {
            return Display.FLEX.getClassName() + " " + direction.getClassName()
                    + (gap == null ? "" : " " + gap.getColumnGap().getClassName() + " " + gap.getRowGap().getClassName())
                    + (cssClass == null ? "" : " " + cssClass);
        }

        @Override
        public LayoutElement element(String tag, Consumer<LitElement> c) {
            children.add(LitElementImpl.render(tag, c)); return this;
        }

        @Override
        public LayoutElement when(String condition, Consumer<LitElement> c) {
            children.add(LitElementImpl.when0(condition, c)); return this;
        }

        @Override
        public LayoutElement forEach(String listPath, Consumer<LitElement> c) {
            children.add(LitElementImpl.forEach0(listPath, c)); return this;
        }

        @Override
        public LayoutElement horizontalLayout(Consumer<LayoutElement> c) {
            var el = new LayoutElementImpl(FlexDirection.ROW); c.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement verticalLayout(Consumer<LayoutElement> c) {
            var el = new LayoutElementImpl(FlexDirection.COLUMN); c.accept(el); children.add(el.render()); return this;
        }


        @Override
        public LayoutElement span(Consumer<SpanElement> configurator) {
            var el = new SpanElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement div(Consumer<DivElement> configurator) {
            var el = new DivElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement avatar(Consumer<AvatarElement> configurator) {
            var el = new AvatarElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement vaadinButton(Consumer<ButtonElement> configurator) {
            var el = new ButtonElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement icon(Consumer<IconElement> configurator) {
            var el = new IconElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement img(Consumer<ImgElement> configurator) {
            var el = new ImgElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement checkbox(Consumer<CheckboxElement> configurator) {
            var el = new CheckboxElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement progressBar(Consumer<ProgressBarElement> configurator) {
            var el = new ProgressBarElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement actionMenu(Consumer<ActionMenuElement> configurator) {
            var el = new ActionMenuElementImpl(); configurator.accept(el); children.add(el.render()); return this;
        }

        @Override
        public LayoutElement html(String rawHtml) { children.add(rawHtml); return this; }

        String render() {
            var sb = new StringBuilder("<div");
            appendCommonAttrs(sb);
            sb.append('>');
            children.forEach(sb::append);
            return sb.append("</div>").toString();
        }
    }

    // ── AvatarElement ───────────────────────────────────────────────────────

    private static class AvatarElementImpl
            extends AbstractElementImpl<AvatarElementImpl>
            implements AvatarElement {

        private String name;
        private String imgSrc;
        private String abbr;

        @Override public AvatarElement name(String nameOrBinding) { this.name   = nameOrBinding; return this; }
        @Override public AvatarElement img(String srcOrBinding)   { this.imgSrc = srcOrBinding;  return this; }
        @Override public AvatarElement abbr(String abbrOrBinding) { this.abbr   = abbrOrBinding; return this; }

        String render() {
            var sb = new StringBuilder("<vaadin-avatar");
            if (name   != null) sb.append(" name=\"").append(name).append('"');
            if (imgSrc != null) sb.append(" img=\"").append(imgSrc).append('"');
            if (abbr   != null) sb.append(" abbr=\"").append(abbr).append('"');
            appendCommonAttrs(sb);
            return sb.append("></vaadin-avatar>").toString();
        }
    }

    // ── ButtonElement ───────────────────────────────────────────────────────

    private static class ButtonElementImpl
            extends AbstractElementImpl<ButtonElementImpl>
            implements ButtonElement {

        private String text;
        private String theme;
        private String onClickFn;
        private String iconHtml;
        private String disabled;

        @Override public ButtonElement text(String textOrBinding)          { this.text      = textOrBinding; return this; }
        @Override public ButtonElement theme(String theme)                  { this.theme     = theme;         return this; }
        @Override public ButtonElement onClick(String functionName)         { this.onClickFn = functionName;  return this; }
        @Override public ButtonElement disabled(String booleanBinding)      { this.disabled  = booleanBinding; return this; }

        @Override
        public ButtonElement icon(Consumer<IconElement> configurator) {
            var el = new IconElementImpl(); configurator.accept(el); this.iconHtml = el.render(); return this;
        }

        String render() {
            var sb = new StringBuilder("<vaadin-button");
            if (theme     != null) sb.append(" theme=\"").append(theme).append('"');
            if (onClickFn != null) sb.append(" @click=\"${").append(onClickFn).append("}\"");
            if (disabled  != null) sb.append(" ?disabled=\"").append(disabled).append('"');
            appendCommonAttrs(sb);
            sb.append('>');
            if (iconHtml != null) sb.append(iconHtml);
            if (text     != null) sb.append(text);
            return sb.append("</vaadin-button>").toString();
        }
    }

    // ── IconElement ─────────────────────────────────────────────────────────

    private static class IconElementImpl
            extends AbstractElementImpl<IconElementImpl>
            implements IconElement {

        private String iconName;
        private String src;

        @Override public IconElement icon(String iconName)      { this.iconName = iconName; return this; }
        @Override public IconElement src(String srcOrBinding)   { this.src      = srcOrBinding; return this; }

        String render() {
            var sb = new StringBuilder("<vaadin-icon");
            sb.append(iconAttributes(iconName));
            if (src      != null) sb.append(" src=\"").append(src).append('"');
            appendCommonAttrs(sb);
            return sb.append("></vaadin-icon>").toString();
        }
    }

    // ── CheckboxElement ─────────────────────────────────────────────────────

    private static class CheckboxElementImpl
            extends AbstractElementImpl<CheckboxElementImpl>
            implements CheckboxElement {

        private String  checked;
        private boolean readOnly;

        @Override public CheckboxElement checked(String booleanBinding) { this.checked  = booleanBinding; return this; }
        @Override public CheckboxElement readOnly()                      { this.readOnly = true;           return this; }

        String render() {
            var sb = new StringBuilder("<vaadin-checkbox");
            if (checked  != null) sb.append(" ?checked=\"").append(checked).append('"');
            if (readOnly) sb.append(" onclick=\"return false;\" onkeydown=\"return false;\"");
            appendCommonAttrs(sb);
            return sb.append("></vaadin-checkbox>").toString();
        }
    }

    // ── ImgElement ──────────────────────────────────────────────────────────

    private static class ImgElementImpl
            extends AbstractElementImpl<ImgElementImpl>
            implements ImgElement {

        private String src;
        private String alt;
        private String width;
        private String height;

        @Override public ImgElement src(String srcOrBinding)    { this.src    = srcOrBinding; return this; }
        @Override public ImgElement alt(String altOrBinding)    { this.alt    = altOrBinding; return this; }
        @Override public ImgElement width(String width)         { this.width  = width;        return this; }
        @Override public ImgElement height(String height)       { this.height = height;       return this; }

        String render() {
            var sb = new StringBuilder("<img");
            if (src    != null) sb.append(" src=\"").append(src).append('"');
            if (alt    != null) sb.append(" alt=\"").append(alt).append('"');
            if (width  != null) sb.append(" width=\"").append(width).append('"');
            if (height != null) sb.append(" height=\"").append(height).append('"');
            appendCommonAttrs(sb);
            return sb.append(" />").toString();
        }
    }

    // ── ProgressBarElement ──────────────────────────────────────────────────

    private static class ProgressBarElementImpl
            extends AbstractElementImpl<ProgressBarElementImpl>
            implements ProgressBarElement {

        private String value;
        private String min;
        private String max;

        @Override public ProgressBarElement value(String valueBinding) { this.value = valueBinding; return this; }
        @Override public ProgressBarElement min(String minBinding)     { this.min   = minBinding;   return this; }
        @Override public ProgressBarElement max(String maxBinding)     { this.max   = maxBinding;   return this; }

        String render() {
            var sb = new StringBuilder("<vaadin-progress-bar");
            if (value != null) sb.append(" value=\"").append(value).append('"');
            if (min   != null) sb.append(" min=\"").append(min).append('"');
            if (max   != null) sb.append(" max=\"").append(max).append('"');
            appendCommonAttrs(sb);
            return sb.append("></vaadin-progress-bar>").toString();
        }
    }

    // ── ActionMenuElement ───────────────────────────────────────────────────

    private static class ActionMenuElementImpl
            extends AbstractElementImpl<ActionMenuElementImpl>
            implements ActionMenuElement {

        /** Makes the ids and anchor names of the menus of different renderers differ. */
        private static final java.util.concurrent.atomic.AtomicInteger MENU_SEQUENCE =
                new java.util.concurrent.atomic.AtomicInteger();

        private String triggerIcon = LucideIcon.ELLIPSIS_VERTICAL.path();
        private String triggerAriaLabel = LocalizationProvider.localize(
                "More actions", "renderer.action_menu.more_aria");
        private final List<Item> items = new ArrayList<>();

        private record Item(String iconName, String label, String theme, String functionName, String hiddenBinding) {}

        @Override public ActionMenuElement triggerIcon(String iconName)       { this.triggerIcon = iconName;      return this; }
        @Override public ActionMenuElement triggerAriaLabel(String ariaLabel) { this.triggerAriaLabel = ariaLabel; return this; }

        @Override
        public ActionMenuElement withItem(String label, String functionName) {
            items.add(new Item(null, label, null, functionName, null));
            return this;
        }

        @Override
        public ActionMenuElement withItem(String iconName, String label, String functionName) {
            items.add(new Item(iconName, label, null, functionName, null));
            return this;
        }

        @Override
        public ActionMenuElement withItem(String iconName, String label, String theme, String functionName) {
            items.add(new Item(iconName, label, theme, functionName, null));
            return this;
        }

        @Override
        public ActionMenuElement withItem(String iconName, String label, String theme, String functionName,
                String hiddenBinding) {
            items.add(new Item(iconName, label, theme, functionName, hiddenBinding));
            return this;
        }

        String render() {
            String id = "holon-am-" + MENU_SEQUENCE.incrementAndGet() + "-${index}";
            String anchor = "--" + id;
            var sb = new StringBuilder("<div class=\"").append(CssClasses.CLASS_HOLON_ACTION_MENU);
            if (classes() != null) sb.append(' ').append(classes());
            sb.append('"');
            if (customProperties != null) sb.append(" style=\"").append(customProperties).append("\"");
            attrs.forEach((k, v) -> sb.append(' ').append(k).append("=\"").append(v).append("\""));
            sb.append('>');

            sb.append("<button type=\"button\" class=\"").append(CssClasses.CLASS_HOLON_ACTION_MENU_TRIGGER)
                    .append("\" aria-haspopup=\"menu\" aria-label=\"")
                    .append(triggerAriaLabel).append('"')
                    .append(" popovertarget=\"").append(id).append('"')
                    .append(" style=\"--holon-action-menu-anchor: ").append(anchor).append("\">")
                    .append("<vaadin-icon").append(iconAttributes(triggerIcon)).append("></vaadin-icon>")
                    .append("</button>");

            sb.append("<div class=\"").append(CssClasses.CLASS_HOLON_ACTION_MENU_PANEL)
                    .append("\" role=\"menu\" popover id=\"").append(id).append('"')
                    .append(" style=\"--holon-action-menu-anchor: ").append(anchor).append("\">");
            for (Item item : items) {
                sb.append("<vaadin-button theme=\"tertiary");
                if (item.theme() != null) sb.append(' ').append(item.theme());
                sb.append('"');
                if (item.hiddenBinding() != null) {
                    sb.append(" ?hidden=\"").append(item.hiddenBinding()).append('"');
                }
                sb.append(" role=\"menuitem\"")
                        .append(" @click=\"${(e) => { e.currentTarget.closest('[popover]').hidePopover(); ")
                        .append(item.functionName()).append("(); }}\">");
                if (item.iconName() != null) {
                    sb.append("<vaadin-icon").append(iconAttributes(item.iconName()))
                            .append(" slot=\"prefix\"></vaadin-icon>");
                }
                sb.append(item.label());
                sb.append("</vaadin-button>");
            }
            sb.append("</div>");

            return sb.append("</div>").toString();
        }
    }
}
