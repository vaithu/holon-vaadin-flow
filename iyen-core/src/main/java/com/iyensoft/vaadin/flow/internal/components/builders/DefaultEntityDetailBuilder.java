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
package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.utils.CoreUIUtils;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.EmptyStates;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.avatar.Avatar;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.builders.DetailPanelBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.LazyTabsBuilder;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.icon.SvgIcon;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.tabs.Tabs;

/**
 * Default {@link EntityDetailBuilder} implementation.
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public class DefaultEntityDetailBuilder<T> extends AbstractEntityDetailConfigurator<T, EntityDetailBuilder<T>>
        implements EntityDetailBuilder<T>, EntityDetailPresentationTarget<T> {

    private DetailView view;

    public DefaultEntityDetailBuilder(EntityListBuilder<T> list) {
        super(list);
    }

    public DefaultEntityDetailBuilder(Class<T> beanType) {
        super(beanType);
    }

    @Override
    protected EntityDetailBuilder<T> getConfigurator() {
        return this;
    }

    @Override
    protected Optional<com.vaadin.flow.component.HasEnabled> hasEnabled() {
        return Optional.ofNullable(getComponent());
    }

    @Override
    protected Optional<com.vaadin.flow.component.HasSize> hasSize() {
        return Optional.ofNullable(getComponent());
    }

    @Override
    protected Optional<com.vaadin.flow.component.HasStyle> hasStyle() {
        return Optional.ofNullable(getComponent());
    }

    @Override
    protected Optional<com.vaadin.flow.component.shared.HasTooltip> hasTooltip() {
        return Optional.empty();
    }

    @Override
    public Function<T, AccentColor> statusTone() {
        return list.statusToneOf();
    }

    @Override
    public EntityDetailPresentationTarget<T> tile(LucideIcon icon, String label, Consumer<T> handler) {
        return tile(icon, label, item -> true, handler);
    }

    @Override
    public EntityDetailPresentationTarget<T> tile(LucideIcon icon, String label, Predicate<T> visibleFor,
            Consumer<T> handler) {
        addTile(icon, label, visibleFor, handler);
        return this;
    }

    @Override
    public EntityDetailPresentationTarget<T> iconAction(LucideIcon icon, String label, Consumer<T> handler) {
        return iconAction(icon, label, item -> true, handler);
    }

    @Override
    public EntityDetailPresentationTarget<T> iconAction(LucideIcon icon, String label, Predicate<T> visibleFor,
            Consumer<T> handler) {
        addIconAction(icon, label, visibleFor, handler);
        return this;
    }

    @Override
    public boolean openById(String id) {
        if (view == null) {
            throw new IllegalStateException("build() must be called before openById(...)");
        }
        return view.openById(id);
    }

    @Override
    public Div build() {
        return build(null);
    }

    @Override
    public Div build(String openId) {
        if (view == null) {
            deriveBack();
            deriveFromBean();
            applyPostProcessors();
            view = new DetailView(getComponent(), openId);
        }
        return getComponent();
    }

    /** The back target comes from the related list route; its label belongs to this detail declaration. */
    private void deriveBack() {
        if (backLabel == null) {
            backLabel = masterTitle == null || masterTitle.isBlank()
                    ? UIUtils.translate("Back", "entity_detail.back")
                    : masterTitle;
        }
        if (backTarget == null) {
            backTarget = list.listViewRoute();
        }
    }

    /** Fills in the title, subtitle and details section from the bean when the declaration omitted them. */
    private void deriveFromBean() {
        java.lang.reflect.Field titleField = BeanFields.titleField(list.entityType());
        if (title == null && titleField != null) {
            title = e -> text(BeanFields.read(e, titleField.getName()));
        }
        if (subtitle == null && titleField != null) {
            BeanFields.editable(list.entityType()).stream()
                    .filter(f -> f.getType() == String.class && !f.getName().equals(titleField.getName()))
                    .findFirst().ifPresent(f -> subtitle = e -> text(BeanFields.read(e, f.getName())));
        }
        java.util.Set<String> shown = new java.util.HashSet<>();
        if (titleField != null && header == null) {
            shown.add(titleField.getName());
        }
        if (panels.isEmpty()) {
            List<java.lang.reflect.Field> fields = BeanFields.editable(list.entityType()).stream()
                    .filter(f -> !shown.contains(f.getName())).toList();
            panel(UIUtils.translate("Details", "entity_detail.details"), e -> {
                KeyValueList details = Components.keyValueList().asFields();
                fields.forEach(f -> details.addItem(new KeyValueItem(BeanFields.humanize(f.getName()),
                        text(BeanFields.format(BeanFields.read(e, f.getName()))))));
                return details;
            });
        }
        if (title == null) {
            title = Object::toString;
        }
    }

    private static String text(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }

    private final class DetailView {

        private final Div host;
        private T selected;
        private boolean detailScreen;
        private boolean mobile;

        DetailView(Div host, String openId) {
            this.host = host;
            host.addClassName(CssClasses.CLASS_APP_VIEW);
            host.addClassName(CssClasses.CLASS_ENTITY_DETAIL_HOST);
            StyleSheetSupport.require(host, "entity-detail.css", EntityMenuEntries.STYLESHEET);
            if (standalone) {
                StyleSheetSupport.require(host, "master-detail-v2.css");
            }
            if (list.isPermitted()) {
                // the route names the record: read it once instead of the initial one and then the named one
                Optional<T> named = openId == null ? Optional.empty() : lookup.apply(openId);
                selected = named.or(initial).orElse(null);
            }
            detailScreen = standalone || ownMaster || (openId != null && selected != null);
            mobile = ViewModeContext.getCurrent().isMobile();
            refreshHook = this::refresh;
            render();
            ViewModeContext.bind(host, mode -> {
                if (mode.isMobile() != mobile) {
                    mobile = mode.isMobile();
                    render();
                }
            });
        }

        private void refresh() {
            selected = reload(selected);
            render();
        }

        boolean openById(String id) {
            if (!list.isPermitted()) {
                return false;
            }
            Optional<T> found = lookup.apply(id);
            found.ifPresent(this::show);
            return found.isPresent();
        }

        private void render() {
            host.removeAll();
            if (!list.isPermitted()) {
                // like the list: nothing is built or read for a user who may not see the entity
                host.add(EmptyStates.noAccess(
                        UIUtils.translate("You don't have access", "entity_list.denied_title"),
                        UIUtils.translate(
                                "Your role doesn't include this screen. Ask an administrator if you need it.",
                                "entity_list.denied_description"), list.accessDenialDetail()));
                return;
            }
            if (standalone && selected == null) {
                host.add(recordNotFound());
                return;
            }
            host.add(mobile ? phone() : desktop());
        }

        private Component recordNotFound() {
            return EmptyStates.noItems(
                    UIUtils.translate(
                            "Record not found", "entity_detail.not_found"),
                    UIUtils.translate(
                            "Open a record from its list.", "entity_detail.open_from_list"));
        }

        private void show(T item) {
            selected = item;
            detailScreen = true;
            render();
        }

        private void showList() {
            detailScreen = false;
            render();
        }

        // ---------------------------------------------------------------- phone

        private Component phone() {
            if (!detailScreen || selected == null) {
                if (ownMaster) {
                    return recordNotFound();
                }
                return list.onOpen(this::show).build();
            }
            // The same pieces as the desktop detail (header, status badges, hero, panels); native-look.css arranges them for
            // the phone: a back/more bar, a centred hero, action tiles and grouped panels.
            DesktopPane pane = new DesktopPane(true);
            pane.sync(selected);
            Div page = new Div();
            page.addClassName(CssClasses.CLASS_ENTITY_DETAIL);
            if (cover != null) {
                page.addClassName(CssClasses.CLASS_ENTITY_DETAIL_MEDIA);
                Component bar = phoneBar();
                var artwork = new java.util.concurrent.atomic.AtomicReference<Component>(
                        Objects.requireNonNull(cover.apply(selected)));
                Div media = new Div(artwork.get(), bar);
                media.addClassName(CssClasses.CLASS_ENTITY_DETAIL_COVER);
                page.add(media);
                if (pane.tabBar != null) {
                    pane.tabBar.addSelectedChangeListener(event -> {
                        boolean compact = pane.tabBar.getSelectedIndex() > 0;
                        page.setClassName(CssClasses.CLASS_ENTITY_DETAIL_COMPACT, compact);
                        if (compact) {
                            Component previous = artwork.getAndSet(null);
                            if (previous != null) {
                                media.remove(previous);
                            }
                            bar.getElement().insertChild(1, pane.headerHolder.getElement());
                        } else {
                            artwork.set(Objects.requireNonNull(cover.apply(selected)));
                            media.addComponentAsFirst(artwork.get());
                            pane.overview.addComponentAsFirst(pane.headerHolder);
                        }
                    });
                }
            } else {
                page.add(phoneBar(), pane.headerComponent());
                if (hasVisibleTiles(selected)) {
                    page.add(phoneTiles());
                }
            }
            page.add(pane.contentBody());
            if (footer != null) {
                Div area = new Div(Objects.requireNonNull(footer.apply(selected)));
                area.addClassName(CssClasses.CLASS_ENTITY_DETAIL_FOOTER);
                page.add(area);
            }
            if (decisions.stream().anyMatch(d -> d.visibleFor().test(selected))) {
                page.add(decisionBar());
            }
            return page;
        }

        /** Back link and the "more" menu, built from the declared actions. */
        private Component phoneBar() {
            // navigate to the list route when it is known, so the address bar and history follow; otherwise swap in place
            Button back = new Button(backLabel, LucideIcon.CHEVRON_LEFT.create(), e -> {
                if (backAction != null) {
                    backAction.run();
                } else if (backTarget != null) {
                    UI.getCurrent().navigate(backTarget);
                } else if (standalone) {
                    host.getUI().ifPresent(ui -> ui.getPage().getHistory().back());
                } else {
                    showList();
                }
            });
            back.addThemeVariants(ButtonVariant.TERTIARY);
            back.addClassName(CssClasses.CLASS_ENTITY_DETAIL_BACK);
            back.setAriaLabel(backLabel);
            Div bar = new Div(back);
            bar.addClassName(CssClasses.CLASS_ENTITY_DETAIL_BAR);
            List<Action<T>> availableActions = actions.stream().filter(a -> a.visibleFor().test(selected)).toList();
            boolean anyMenuAction = selected != null
                    && menuActions.stream().anyMatch(a -> a.visibleFor() == null || a.visibleFor().test(selected));
            if (selected != null || !availableActions.isEmpty() || anyMenuAction) {
                T item = selected;
                var more = EntityMenuEntries.ellipsisButton(CssClasses.CLASS_ENTITY_DETAIL_MORE, menu -> {
                    EntityMenuEntries.addEntry(menu, LucideIcon.REFRESH_CW,
                            UIUtils.translate("Refresh", "entity_list.refresh"), false, this::refresh);
                    availableActions.forEach(a -> EntityMenuEntries.addEntry(menu, a.icon(), a.label(), false, () -> {
                        if (selected != null && a.visibleFor().test(selected)) {
                            a.handler().accept(selected);
                        }
                    }));
                    // the declared menu actions follow, and the screen is rebuilt for the item as it is after one has run
                    fillMenuActions(menu, item, done -> {
                        selected = reload(done);
                        render();
                    });
                });
                bar.add(more);
            }
            return bar;
        }

        /** The item as it is stored now, or the given one when it can no longer be found. */
        private T reload(T item) {
            return lookup.apply(String.valueOf(list.identityExtractor().apply(item))).orElse(item);
        }

        /**
         * Adds the menu actions that apply to the item as entries of the menu. After an action has run, {@code
         * afterAction} gets the item so that the screen can show its new state.
         *
         * @return whether at least one entry was added
         */
        private boolean fillMenuActions(com.vaadin.flow.component.contextmenu.HasMenuItems menu, T item,
                Consumer<T> afterAction) {
            boolean any = false;
            for (MenuAction<T> a : menuActions) {
                if (item == null || a.visibleFor() != null && !a.visibleFor().test(item)) {
                    continue;
                }
                EntityMenuEntries.addEntry(menu, a.icon(), a.label(), a.destructive(), () -> {
                    a.handler().accept(item);
                    afterAction.accept(item);
                });
                any = true;
            }
            return any;
        }

        /** The decision buttons in the phone's final action row. */
        private Component decisionBar() {
            StickyActionBar bar = new StickyActionBar();
            decisions.stream().filter(d -> selected != null && d.visibleFor().test(selected))
                    .forEach(d -> bar.addAction(decisionButton(d, true, () -> selected)));
            return bar;
        }

        /** @param item the item the decision applies to, read when the button is clicked, so it follows the selection */
        private Button decisionButton(Decision<T> d, boolean phone, Supplier<T> item) {
            Button button = new Button(d.label(), d.icon().create(), e -> {
                T target = item.get();
                if (target != null && d.visibleFor().test(target)) {
                    d.handler().accept(target);
                }
            });
            button.addThemeVariants(ButtonVariant.PRIMARY);
            button.addClassNames(CssClasses.CLASS_ENTITY_DETAIL_DECISION, CssClasses.CLASS_ENTITY_DETAIL_DECISION_2 + toneName(d.tone()));
            return button;
        }

        private static String toneName(AccentColor tone) {
            return tone == null ? "accent" : MobileDetail.toneOf(tone).name().toLowerCase();
        }

        /** The declared tiles as a row of icon-over-label buttons. */
        private Component phoneTiles() {
            Div row = new Div();
            row.addClassName(CssClasses.CLASS_ENTITY_DETAIL_TILES);
            tiles.stream().filter(t -> selected != null && t.visibleFor().test(selected)).forEach(t -> {
                SvgIcon glyph = t.icon().create();
                Span label = new Span(t.label());
                NativeButton tile = new NativeButton();
                tile.add(glyph, label);
                tile.addClassName(CssClasses.CLASS_ENTITY_DETAIL_TILE);
                tile.addClickListener(e -> {
                    if (selected != null && t.visibleFor().test(selected)) {
                        t.handler().accept(selected);
                    }
                });
                row.add(tile);
            });
            return row;
        }

        private boolean hasVisibleTiles(T item) {
            return item != null && tiles.stream().anyMatch(t -> t.visibleFor().test(item));
        }

        // -------------------------------------------------------------- desktop

        private Component desktop() {
            // Nothing to put beside a list: show the list screen itself, which says so with its empty state and offers
            // to create the first one. The count is only asked for when no initial item was found.
            if (treeSource == null && selected == null && list.totalCount() == 0) {
                return list.build();
            }
            DesktopPane pane = new DesktopPane(false);
            if (standalone) {
                pane.body().addClassName(CssClasses.CLASS_DETAIL_VIEW);
                pane.sync(selected);
                return pane.body();
            }
            var layoutRef = new java.util.concurrent.atomic.AtomicReference<MasterDetailLayout<T>>();
            java.util.function.Supplier<Component> collapseButton = !collapsibleMaster ? null
                    : () -> Components.button().icon(LucideIcon.CHEVRONS_LEFT).tertiary()
                            .ariaLabel("Collapse list", "entity_detail.collapse_list_aria")
                            .tooltipText(com.holonplatform.vaadin.flow.i18n.LocalizationProvider.localize(
                                    "Collapse list", "entity_detail.collapse_list_tooltip"))
                            .styleName(CssClasses.CLASS_MDL_MASTER_COLLAPSE)
                            .onClick(e -> layoutRef.get().setMasterCollapsed(true))
                            .build();
            MasterDetailLayout<T> built = Components.masterDetail(list.entityType())
                    .fullHeight()
                    .viewMode(ViewModeContext.getCurrent())
                    .withUrlSync(e -> String.valueOf(list.identityExtractor().apply(e)), id -> lookup.apply(id))
                    .withInitialItem(() -> Optional.ofNullable(selected))
                    .withAutoSelect()
                    .withListingItemIndexProvider((item, context) -> {
                        Integer position = list.indexOf(item, context);
                        if (position != null && (context == null || context.searchText() == null
                                || context.searchText().isBlank())) {
                            DefaultEntityListBuilder.markOpened(backTarget, list.identityExtractor().apply(item), position);
                        }
                        return position;
                    })
                    .master(treeSource == null
                            ? m -> list.configureMasterPane(m, masterRow, masterTitle, collapseButton)
                            : m -> m
                            .materialHeader(h -> h.variant(MaterialHeader.Variant.SMALL)
                                    .headline(masterTitle == null ? "" : masterTitle))
                            .tree(treeSource, treeOptions))
                    .detail(d -> d
                            .withDetailSync(pane::sync)
                            .content(pane.body()))
                    .build();
            layoutRef.set(built);
            return built;
        }

        /** The detail: composed from its MaterialHeader and the declared hero and panels. */
        private final class DesktopPane {

            private T current;
            /** Holds the ellipsis menu of the header, which {@link #sync} builds again for each item. */
            private final Div menuHolder = new Div();
            private final Avatar avatar = Components.avatar("?").build();
            private final Div headerHolder = new Div();
            private final Div heroHolder = new Div();
            private final Div coverHolder = new Div();
            private final Div footerHolder = new Div();
            private final List<Div> holders = new ArrayList<>();
            /** The builder of each custom panel, kept so its header can be configured for each item. */
            private final List<DetailPanelBuilder> configurators = new ArrayList<>();
            private final Div extra = contentFn == null ? null : new Div();
            /** Your own blocks of a composed overview, rebuilt for each item. */
            private final List<Div> blocks = new ArrayList<>();
            private final List<Function<T, Component>> blockFns = new ArrayList<>();
            private final Div body = new Div();
            /** Hero and panels: what the first tab shows. */
            private final Div overview = new Div();
            /** The overview itself when there are no content tabs, otherwise the tab bar, overview and tab content. */
            private final Div contentBody = contentTabs.isEmpty() ? overview : new Div();
            private Tabs tabBar;
            private List<ContentTab<T>> visibleTabs = List.of();
            private T tabItem;
            private final java.util.Map<Integer, Div> tabHolders = new java.util.HashMap<>();
            private final java.util.Map<Integer, T> filledFor = new java.util.HashMap<>();

            private final boolean phone;

            DesktopPane(boolean phone) {
                this.phone = phone;
                body.addClassName(CssClasses.CLASS_ENTITY_DETAIL_FULL_WIDTH);
                body.addClassName(CssClasses.CLASS_ENTITY_DETAIL_BODY);
                overview.addClassName(CssClasses.CLASS_ENTITY_DETAIL_OVERVIEW);
                if (!phone && cover != null) {
                    coverHolder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_COVER);
                    overview.add(coverHolder);
                }
                if (phone && cover != null) {
                    overview.add(headerHolder);
                    if (hasVisibleTiles(selected)) {
                        overview.add(phoneTiles());
                    }
                }
                heroHolder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_HERO);
                headerHolder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_HEADER);
                overview.addClassName(CssClasses.CLASS_ENTITY_DETAIL_FULL_WIDTH);
                if (!contentTabs.isEmpty()) {
                    contentBody.addClassName(CssClasses.CLASS_ENTITY_DETAIL_FULL_WIDTH);
                    contentBody.addClassName(CssClasses.CLASS_ENTITY_DETAIL_BODY_CONTENT);
                }
                if (phone && cover != null) {
                    body.add(contentBody);
                } else {
                    body.add(headerHolder, contentBody);
                }
                if (!phone && footer != null) {
                    footerHolder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_FOOTER);
                    body.add(footerHolder);
                }
                // one panel per declaration, built once; the overview arranges them below
                List<Component> panels = new ArrayList<>();
                DefaultEntityDetailBuilder.this.panels.forEach(p -> {
                    Div holder = new Div();
                    holder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_CUSTOM);
                    holders.add(holder);
                    DetailPanelBuilder builder = Components.detailPanel(p.title()).content(holder);
                    configurators.add(builder);
                    panels.add(builder.build());
                });
                if (contentFn != null) {
                    extra.addClassName(CssClasses.CLASS_ENTITY_DETAIL_CONTENT);
                }
                if (layoutItems == null) {
                    if (hero != null) {
                        overview.add(heroHolder);
                    }
                    panels.forEach(overview::add);
                    if (contentFn != null) {
                        overview.add(extra);
                    }
                } else {
                    arrange(panels);
                }
            }

            /** Arranges the overview in the order the caller composed with {@code layout(...)}. */
            private void arrange(List<Component> panels) {
                java.util.Set<Integer> placed = new java.util.HashSet<>();
                for (LayoutItem<T> item : layoutItems) {
                    switch (item.kind()) {
                    case "hero" -> {
                        if (hero != null) {
                            overview.add(heroHolder);
                        }
                    }
                    case "panel" -> {
                        int index = -1;
                        for (int i = 0; i < DefaultEntityDetailBuilder.this.panels.size() && index < 0; i++) {
                            if (DefaultEntityDetailBuilder.this.panels.get(i).title().equals(item.title())) {
                                index = i;
                            }
                        }
                        if (index < 0) {
                            throw new IllegalArgumentException("No panel titled \"" + item.title() + "\"");
                        }
                        if (placed.add(index)) {
                            overview.add(panels.get(index));
                        }
                    }
                    case "panels" -> {
                        for (int i = 0; i < panels.size(); i++) {
                            if (placed.add(i)) {
                                overview.add(panels.get(i));
                            }
                        }
                    }
                    case "content" -> {
                        if (contentFn != null) {
                            overview.add(extra);
                        }
                    }
                    default -> {
                        Div holder = new Div();
                        holder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_BLOCK);
                        blocks.add(holder);
                        blockFns.add(item.custom());
                        overview.add(holder);
                    }
                    }
                }
            }

            /**
             * Keeps one cached lazy tab bar while the visible tabs stay the same, so selecting another row only
             * refreshes the open tab in place instead of re-creating the bar and overview.
             */
            private void rebuildTabs(T item) {
                List<ContentTab<T>> nowVisible = contentTabs.stream().filter(tab -> tab.visibleFor().test(item))
                        .toList();
                tabItem = item;
                filledFor.clear();
                if (tabBar != null && nowVisible.equals(visibleTabs)) {
                    refreshSelectedTab();
                    return;
                }
                ContentTab<T> previouslySelected = tabBar != null && tabBar.getSelectedIndex() > 0
                        ? visibleTabs.get(tabBar.getSelectedIndex() - 1) : null;
                visibleTabs = nowVisible;
                contentBody.removeAll();
                tabBar = null;
                tabHolders.clear();
                clearOverview();
                if (visibleTabs.isEmpty()) {
                    populateOverview(item);
                    contentBody.add(overview);
                    return;
                }

                // each tab's holder is created when the tab is first opened and filled for the current item
                LazyTabsBuilder lazy = Components.lazyTabs().cacheEnabled();
                lazy.withLazyTab(overviewLabel, () -> overview);
                for (int i = 0; i < visibleTabs.size(); i++) {
                    Div holder = new Div();
                    holder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_CONTENT);
                    tabHolders.put(i + 1, holder);
                    lazy.withLazyTab(visibleTabs.get(i).label(), () -> holder);
                }
                int selectedIndex = previouslySelected == null ? 0 : visibleTabs.indexOf(previouslySelected) + 1;
                lazy.selectedIndex(Math.max(selectedIndex, 0));
                lazy.styleName(CssClasses.CLASS_ENTITY_DETAIL_TABS);
                tabBar = lazy.build();
                tabBar.addSelectedChangeListener(event -> refreshSelectedTab());
                contentBody.add(tabBar, lazy.getContentContainer());
                refreshSelectedTab();
            }

            /** Fills the open tab for the current entity unless it already shows it. */
            private void refreshSelectedTab() {
                if (tabBar == null || tabItem == null) {
                    return;
                }
                int index = Math.max(tabBar.getSelectedIndex(), 0);
                if (index > 0 && filledFor.containsKey(0)) {
                    clearOverview();
                    filledFor.remove(0);
                }
                if (filledFor.get(index) == tabItem) {
                    return;
                }
                if (index == 0) {
                    populateOverview(tabItem);
                } else {
                    Div holder = tabHolders.get(index);
                    holder.removeAll();
                    holder.add(Objects.requireNonNull(visibleTabs.get(index - 1).content().apply(tabItem),
                            "tab content must not return null"));
                }
                filledFor.put(index, tabItem);
            }
            private void clearOverview() {
                heroHolder.removeAll();
                coverHolder.removeAll();
                if (extra != null) {
                    extra.removeAll();
                }
                blocks.forEach(Div::removeAll);
                holders.forEach(Div::removeAll);
            }

            Component body() {
                return body;
            }

            Component headerComponent() {
                return headerHolder;
            }

            Component contentBody() {
                return contentBody;
            }

            /** The ellipsis button for the item: Refresh and the declared menu actions that apply to it. */
            private Button menuFor(T item) {
                return EntityMenuEntries.ellipsisButton("entity-detail__menu", menu -> {
                    EntityMenuEntries.addEntry(menu, LucideIcon.REFRESH_CW,
                            UIUtils.translate("Refresh", "entity_list.refresh"), false, DetailView.this::refresh);
                    fillMenuActions(menu, item, done -> sync(reload(done)));
                });
            }

            void sync(T e) {
                if (!contentTabs.isEmpty()) {
                    // Inactive cached tabs must not keep the previously selected entity alive.
                    clearOverview();
                    tabHolders.values().forEach(Div::removeAll);
                    filledFor.clear();
                }
                current = e;
                selected = e;
                DefaultEntityListBuilder.markOpened(backTarget, list.identityExtractor().apply(e));
                menuHolder.removeAll();
                menuHolder.add(menuFor(e));
                String name = title.apply(e);
                headerHolder.removeAll();
                headerHolder.add(createHeader(e, name));
                if (!phone && footer != null) {
                    footerHolder.removeAll();
                    footerHolder.add(Objects.requireNonNull(footer.apply(e)));
                }
                if (contentTabs.isEmpty()) {
                    populateOverview(e);
                } else {
                    rebuildTabs(e);
                }
            }

            private void populateOverview(T e) {
                if (!phone && cover != null) {
                    coverHolder.removeAll();
                    coverHolder.add(Objects.requireNonNull(cover.apply(e)));
                }
                if (hero != null) {
                    heroHolder.removeAll();
                    heroHolder.add(Objects.requireNonNull(hero.apply(e), "hero must not return null"));
                }
                if (contentFn != null) {
                    extra.removeAll();
                    extra.add(contentFn.apply(e));
                }
                for (int i = 0; i < blocks.size(); i++) {
                    blocks.get(i).removeAll();
                    blocks.get(i).add(blockFns.get(i).apply(e));
                }
                for (int i = 0; i < DefaultEntityDetailBuilder.this.panels.size(); i++) {
                    Panel<T> panel = DefaultEntityDetailBuilder.this.panels.get(i);
                    Div holder = holders.get(i);
                    holder.removeAll();
                    holder.add(panel.content().apply(e));
                    if (panel.header() != null) {
                        panel.header().accept(e, configurators.get(i));
                    }
                }
            }

            private MaterialHeader createHeader(T item, String name) {
                MaterialHeader result;
                if (header != null) {
                    result = Objects.requireNonNull(header.apply(item), "header must not return null");
                } else {
                    avatar.setName(name);
                    result = Components.materialHeader()
                            .variant(MaterialHeader.Variant.SMALL)
                            .media(avatar)
                            .headline(name)
                            .subtitle(new Span(subtitle == null ? "" : subtitle.apply(item)))
                            .build();
                }
                result.setViewMode(ViewModeContext.getCurrent());
                result.setSticky(true);
                if (!phone) {
                    if (collapsibleMaster) {
                        // Shown by CSS only while the master pane is collapsed, like the app drawer toggle
                        var expand = Components.button().icon(LucideIcon.CHEVRONS_RIGHT).tertiary()
                                .ariaLabel("Expand list", "entity_detail.expand_list_aria")
                                .tooltipText(com.holonplatform.vaadin.flow.i18n.LocalizationProvider.localize(
                                        "Expand list", "entity_detail.expand_list_tooltip"))
                                .styleName(CssClasses.CLASS_MDL_MASTER_EXPAND)
                                .onClick(ev -> {
                                    Component c = ev.getSource();
                                    while (c != null && !(c instanceof MasterDetailLayout)) {
                                        c = c.getParent().orElse(null);
                                    }
                                    if (c instanceof MasterDetailLayout<?> layout) {
                                        layout.setMasterCollapsed(false);
                                    }
                                }).build();
                        result.addToLeading(expand);
                        result.getLeadingSlot().addComponentAsFirst(expand);
                    }
                    List<BreadcrumbsItem> crumbs = new ArrayList<>(
                            breadcrumb.stream().map(Crumb::toItem).toList());
                    crumbs.add(new BreadcrumbsItem(name));
                    result.setBreadcrumbs(Components.breadcrumb()
                            .add(crumbs.toArray(BreadcrumbsItem[]::new)).build());
                    List<Component> trailing = new ArrayList<>();
                    actions.stream().filter(a -> a.visibleFor().test(item)).forEach(a -> trailing.add(action(a)));
                    decisions.stream().filter(d -> d.visibleFor().test(item))
                            .forEach(d -> trailing.add(decisionButton(d, false, () -> current)));
                    menuHolder.addClassName(CssClasses.CLASS_ENTITY_DETAIL_MENU_HOLDER);
                    trailing.add(menuHolder);
                    trailing.add(closeButton());
                    result.addToTrailing(trailing.toArray(Component[]::new));
                }
                return result;
            }

            /** Goes to the nearest breadcrumb with a path, otherwise back in the browser history. */
            private Component closeButton() {
                String target = breadcrumb.stream().map(Crumb::path).filter(p -> p != null && !p.isEmpty())
                        .reduce((first, second) -> second).orElse(null);

                Button close = CoreUIUtils.createCloseButton();
                ButtonConfigurator.configure(close).tertiary().iconRounded()
                        .withFocusShortcutKey(Key.KEY_W, KeyModifier.CONTROL);
                close.addClickListener(event -> {
                    if (target != null) {
                        event.getSource().getUI().ifPresent(ui -> ui.navigate(target));
                    } else {
                        event.getSource().getUI().ifPresent(ui -> ui.getPage().getHistory().back());
                    }
                });
                return close;
            }

            private Component action(Action<T> a) {
                Runnable run = () -> {
                    if (current != null && a.visibleFor().test(current)) {
                        a.handler().accept(current);
                    }
                };
                if (a.iconOnly()) {
                    return Components.button().icon(a.icon()).tertiary().iconRounded().ariaLabel(a.label())
                            .withClickListener(ev -> run.run()).build();
                }
                var button = Components.button().text(a.label()).icon(a.icon());
                if (a.primary()) {
                    button.primary();
                }
                return button.withClickListener(ev -> run.run()).build();
            }
        }
    }

}
