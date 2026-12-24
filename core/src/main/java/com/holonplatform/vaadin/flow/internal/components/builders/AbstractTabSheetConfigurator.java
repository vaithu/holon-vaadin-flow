package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.core.Initializer;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.LazyComponent;
import com.holonplatform.vaadin.flow.components.builders.TabSheetConfigurator;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.*;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.tabs.TabSheetVariant;

import java.util.Optional;

public abstract class AbstractTabSheetConfigurator<C extends TabSheetConfigurator<C>>
        extends AbstractLocalizableComponentConfigurator<TabSheet, C> implements TabSheetConfigurator<C> {

    /**
     * Constructor.
     *
     * @param component The component instance (not null)
     */
    public AbstractTabSheetConfigurator(TabSheet component) {
        super(component);
    }

    @Override
    public C withSelectedChangeListener(ComponentEventListener<TabSheet.SelectedChangeEvent> listener) {
        getComponent().addSelectedChangeListener(listener);
        return getConfigurator();
    }

    @Override
    public C withTab(Component tabContent, Component content) {
        getComponent().add(tabContent, content);
        return getConfigurator();
    }

    @Override
    public C withTab(Tab tab, Component content) {
        getComponent().add(tab, content);
        return getConfigurator();
    }

    @Override
    public C withTab(Tab tab, Component content, int position) {
        getComponent().add(tab, content, position);
        return getConfigurator();
    }

    @Override
    public C withTab(String tabText, Component content) {
        getComponent().add(tabText, content);
        return getConfigurator();
    }

    @Override
    public C prefixComponent(Component component) {
        getComponent().setPrefixComponent(component);
        return getConfigurator();
    }

    @Override
    public C suffixComponent(Component component) {
        getComponent().setSuffixComponent(component);
        return getConfigurator();
    }

    @Override
    public C bordered() {
        getComponent().addThemeName("bordered");
        return getConfigurator();
    }

    @Override
    public C withTab(Component icon, String tabText, Component component) {
        Tab tab = new Tab(new Span(tabText));
        tab.addComponentAsFirst(icon);
        getComponent().add(tab, component);
        return getConfigurator();
    }

    @Override
    public C withTab(Component icon, String tabText, Initializer<Component> initializer) {
        return withTab(icon, tabText, initializer.get());
    }

    @Override
    public C withTab(Tab tab, Initializer<Component> initializer) {
        return withTab(tab, initializer.get());
    }

    @Override
    public C withTab(String tabText, Initializer<Component> initializer) {
        return withTab(tabText, initializer.get());
    }

    @Override
    public C withTab(Component icon, String tabText, LazyComponent component) {
        Tab tab = new Tab(new Span(tabText));
        tab.addComponentAsFirst(icon);
        getComponent().add(tab, component);
        return getConfigurator();
    }

    @Override
    public C withTab(Tab tab, LazyComponent component) {
        getComponent().add(tab, component);
        return getConfigurator();
    }

    @Override
    public C withTab(String tabText, LazyComponent component) {
        getComponent().add(tabText, component);
        return getConfigurator();
    }

    // ── Localizable overloads ──────────────────────────────────────────────

    @Override
    public C withTab(Localizable tabText, Component content) {
        return withTab(resolve(tabText), content);
    }

    @Override
    public C withTab(Localizable tabText, Initializer<Component> initializer) {
        return withTab(resolve(tabText), initializer.get());
    }

    @Override
    public C withTab(Component icon, Localizable tabText, Component content) {
        return withTab(icon, resolve(tabText), content);
    }

    @Override
    public C withTab(Component icon, Localizable tabText, Initializer<Component> initializer) {
        return withTab(icon, resolve(tabText), initializer.get());
    }

    @Override
    public C withTab(Localizable tabText, LazyComponent component) {
        return withTab(resolve(tabText), component);
    }

    @Override
    public C withTab(Component icon, Localizable tabText, LazyComponent component) {
        return withTab(icon, resolve(tabText), component);
    }

    private static String resolve(Localizable l) {
        return LocalizationProvider.localize(l)
                .orElseGet(() -> l.getMessage() != null ? l.getMessage() : "");
    }

    /**
     * Add given theme variants to the component.
     *
     * @param variants The theme variants to content
     * @return this
     */
    @Override
    public C withThemeVariants(TabSheetVariant... variants) {
        return getConfigurator();
    }

    /**
     * If the component supports {@link HasSize}, return the component as {@link HasSize}.
     *
     * @return Optional component as {@link HasSize}, if supported
     */
    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.of(getComponent());
    }

    /**
     * If the component supports {@link HasStyle}, return the component as {@link HasStyle}.
     *
     * @return Optional component as {@link HasStyle}, if supported
     */
    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.of(getComponent());
    }

    /**
     * If the component supports {@link HasEnabled}, return the component as {@link HasEnabled}.
     *
     * @return Optional component as {@link HasEnabled}, if supported
     */
    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.empty();
    }

    /**
     * If the component supports {@link HasTooltip}, return the component as {@link HasTooltip}.
     *
     * @return Optional component as {@link HasTooltip}, if supported
     */
    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }
}
