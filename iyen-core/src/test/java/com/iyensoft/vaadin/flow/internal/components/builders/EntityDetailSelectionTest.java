package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EntityDetailSelectionTest {
    @Test
    void standaloneDetailNeverMountsAMasterAndPhoneBackUsesTheHostCallback() {
        for (var mode : new ViewMode[]{ViewMode.DESKTOP, ViewMode.MOBILE}) {
            try (var modes = mockStatic(ViewModeContext.class)) {
                modes.when(ViewModeContext::getCurrent).thenReturn(mode);
                var back = new java.util.concurrent.atomic.AtomicInteger();
                var detail = definition().standalone().backLabel("Back to roles").onBack(back::incrementAndGet).build();
                assertTrue(containsDetail(detail.component()));
                assertEquals(0, countComponents(detail.component(),
                        com.iyensoft.vaadin.flow.components.MasterDetailLayout.class));
                assertEquals(0, countComponents(detail.component(), com.vaadin.flow.component.grid.Grid.class));
                assertEquals(0, countComponents(detail.component(), com.vaadin.flow.component.virtuallist.VirtualList.class));
                if (mode.isMobile()) {
                    clickBack(detail.component());
                    assertEquals(1, back.get());
                    assertTrue(containsDetail(detail.component()));
                }
            }
        }
    }

    @Test
    void standaloneCanResolveARouteAfterBuildingWithoutAnInitialSelection() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            var detail = definition().initial(Optional::empty).standalone().build();
            assertFalse(containsDetail(detail.component()));
            assertTrue(detail.openById("one"));
            assertTrue(containsDetail(detail.component()));
            assertEquals(0, countComponents(detail.component(), com.vaadin.flow.component.grid.Grid.class));
        }
    }

    private void clickBack(Component component) {
        if (component instanceof com.vaadin.flow.component.button.Button button
                && "Back to roles".equals(button.getText())) {
            button.click();
        } else {
            component.getChildren().forEach(this::clickBack);
        }
    }

    @Test
    void conditionalTabsAndTilesAreAddedOnlyForMatchingEntities() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            Item one = new Item();
            Item two = new Item();
            two.setName("two");
            var detail = definition()
                    .initial(() -> Optional.of(one))
                    .lookup(id -> switch (id) {
                        case "one" -> Optional.of(one);
                        case "two" -> Optional.of(two);
                        default -> Optional.empty();
                    })
                    .tab("Private", item -> "one".equals(item.getName()), item -> new Span("Private content"))
                    .tile(VaadinIcon.EDIT, "Edit", item -> "one".equals(item.getName()), item -> {})
                    .build();

            assertTrue(detail.openById("one"));
            assertEquals(2, findTabs(detail.component()).getChildren().count());
            assertEquals(1, countComponents(detail.component(), com.vaadin.flow.component.html.NativeButton.class));

            assertTrue(detail.openById("two"));
            assertNull(findTabs(detail.component()));
            assertEquals(0, countComponents(detail.component(), com.vaadin.flow.component.html.NativeButton.class));
        }
    }

    @Test
    void conditionalDesktopActionsAndDecisionsAreAddedOnlyForMatchingEntities() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            Item one = new Item();
            var permitted = new java.util.concurrent.atomic.AtomicBoolean(true);
            var detail = definition()
                    .initial(() -> Optional.of(one))
                    .action("Edit", VaadinIcon.EDIT, item -> permitted.get(), item -> {})
                    .primaryAction("Publish", VaadinIcon.CHECK, item -> permitted.get(), item -> {})
                    .iconAction(VaadinIcon.PRINT, "Print", item -> permitted.get(), item -> {})
                    .decision("Approve", VaadinIcon.CHECK, null, item -> permitted.get(), item -> {})
                    .build();

            assertTrue(detail.openById("one"));
            selectFirstDesktopItem(detail.component());
            assertEquals(1, buttonTextCount(detail.component(), "Edit"));
            assertEquals(1, buttonTextCount(detail.component(), "Publish"));
            assertEquals(1, buttonAriaLabelCount(detail.component(), "Print"));
            assertEquals(1, buttonTextCount(detail.component(), "Approve"));

            permitted.set(false);
            assertTrue(detail.openById("one"));
            selectFirstDesktopItem(detail.component());
            assertEquals(0, buttonTextCount(detail.component(), "Edit"));
            assertEquals(0, buttonTextCount(detail.component(), "Publish"));
            assertEquals(0, buttonAriaLabelCount(detail.component(), "Print"));
            assertEquals(0, buttonTextCount(detail.component(), "Approve"));
        }
    }

    @Test
    void inactiveTabContentIsDiscardedAndOverviewIsRebuiltOnlyOnReturn() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var overviewCalls = new java.util.concurrent.atomic.AtomicInteger();
            var tabCalls = new java.util.concurrent.atomic.AtomicInteger();
            var detail = definition()
                    .panel("Lazy overview", item -> {
                        overviewCalls.incrementAndGet();
                        return new Span("Overview payload");
                    })
                    .tab("History", item -> {
                        tabCalls.incrementAndGet();
                        return new Span("History payload");
                    }).build();
            assertTrue(detail.openById("one"));
            var tabs = findTabs(detail.component());
            int initial = overviewCalls.get();
            assertEquals(0, tabCalls.get());
            tabs.setSelectedIndex(1);
            assertEquals(initial, overviewCalls.get());
            assertEquals(1, tabCalls.get());
            assertEquals(0, textCount(detail.component(), "Overview payload"));
            assertEquals(1, textCount(detail.component(), "History payload"));
            tabs.setSelectedIndex(0);
            assertEquals(initial + 1, overviewCalls.get());
            assertEquals(0, textCount(detail.component(), "History payload"));
            assertEquals(1, textCount(detail.component(), "Overview payload"));
            tabs.setSelectedIndex(1);
            assertEquals(1, tabCalls.get(), "cached tab content is reused for the same item");
        }
    }

    private com.vaadin.flow.component.tabs.Tabs findTabs(Component component) {
        if (component instanceof com.vaadin.flow.component.tabs.Tabs tabs) {
            return tabs;
        }
        return component.getChildren().map(this::findTabs).filter(java.util.Objects::nonNull)
                .findFirst().orElse(null);
    }

    @Test
    void coverAndFooterStaySingleAndKeepContentAcrossViewportChanges() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            var bindings = new java.util.IdentityHashMap<Component, com.vaadin.flow.function.SerializableConsumer<ViewMode>>();
            modes.when(() -> ViewModeContext.bind(any(), any())).thenAnswer(invocation -> {
                bindings.put(invocation.getArgument(0), invocation.getArgument(1));
                return null;
            });
            var detail = definition()
                    .cover(item -> new Span("Cover " + item.getName()))
                    .footer(item -> new Span("Actions " + item.getName())).build();
            assertTrue(detail.openById("one"));
            for (var mode : new ViewMode[]{ViewMode.DESKTOP, ViewMode.MOBILE, ViewMode.DESKTOP}) {
                modes.when(ViewModeContext::getCurrent).thenReturn(mode);
                bindings.get(detail.component()).accept(mode);
                if (!mode.isMobile()) {
                    var master = (com.iyensoft.vaadin.flow.components.MasterDetailLayout<?>)
                            detail.component().getChildren().findFirst().orElseThrow();
                    master.selectFirst(mode);
                }
                assertEquals(1, textCount(detail.component(), "Cover one"));
                assertEquals(1, textCount(detail.component(), "Actions one"));
                assertTrue(containsDetail(detail.component()));
            }
        }
    }

    private long textCount(Component component, String text) {
        return (component instanceof Span span && text.equals(span.getText()) ? 1 : 0)
                + component.getChildren().mapToLong(child -> textCount(child, text)).sum();
    }

    private long countComponents(Component component, Class<? extends Component> type) {
        return (type.isInstance(component) ? 1 : 0)
                + component.getChildren().mapToLong(child -> countComponents(child, type)).sum();
    }

    private long buttonTextCount(Component component, String text) {
        return (component instanceof com.vaadin.flow.component.button.Button button && text.equals(button.getText())
                ? 1 : 0) + component.getChildren().mapToLong(child -> buttonTextCount(child, text)).sum();
    }

    private long buttonAriaLabelCount(Component component, String label) {
        return (component instanceof com.vaadin.flow.component.button.Button button
                && label.equals(button.getElement().getAttribute("aria-label")) ? 1 : 0)
                + component.getChildren().mapToLong(child -> buttonAriaLabelCount(child, label)).sum();
    }

    private void selectFirstDesktopItem(Component component) {
        var master = (com.iyensoft.vaadin.flow.components.MasterDetailLayout<?>)
                component.getChildren().findFirst().orElseThrow();
        master.selectFirst(ViewMode.DESKTOP);
    }

    @Test
    void declaredHeroStripIsRenderedInThePhoneDetail() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var definition = definition().hero(item -> Components.heroStrip()
                    .header(header -> header.name(item.getName())).build());
            var detail = definition.build();

            assertTrue(detail.openById("one"));
            assertTrue(containsHero(detail.component()));
        }
    }

    @Test
    void defaultPhoneScreenStillStartsWithList() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var view = new EntityDetailView<>(definition()) {};
            assertFalse(containsDetail(view));
        }
    }

    @Test
    void embeddedPhoneScreenOpensExplicitEntity() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var view = new EntityDetailView<>(definition(), "one") {};
            assertTrue(containsDetail(view));
            assertTrue(containsMaterialHeader(view));
            assertFalse(view.openById("missing"));
            assertTrue(containsDetail(view));
        }
    }

    @Test
    void explicitSelectionIsRetainedWhenViewportBecomesMobile() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            var bindings = new java.util.IdentityHashMap<Component, com.vaadin.flow.function.SerializableConsumer<ViewMode>>();
            modes.when(() -> ViewModeContext.bind(any(), any())).thenAnswer(invocation -> {
                bindings.put(invocation.getArgument(0), invocation.getArgument(1));
                return null;
            });
            var detail = definition().build();
            assertTrue(detail.openById("one"));
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            bindings.get(detail.component()).accept(ViewMode.MOBILE);
            assertTrue(containsDetail(detail.component()));
        }
    }

    @Test
    void embeddedSelectionDoesNotBypassLookupAuthorization() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var definition = definition().lookup(id -> { throw new SecurityException("Denied"); });
            assertThrows(SecurityException.class, () -> new EntityDetailView<>(definition, "one") {});
        }
    }

    private EntityDetailBuilder<Item> definition() {
        Item item = new Item();
        var source = new EntityListBuilder.DataSource<Item>() {
            public Stream<Item> fetch(int offset, int limit, String text,
                    com.holonplatform.core.query.QueryFilter filter, com.holonplatform.core.query.QuerySort sort) {
                return offset == 0 ? Stream.of(item) : Stream.empty();
            }
            public long count(com.holonplatform.core.query.QueryFilter filter) { return 1; }
        };
        return EntityDetailBuilder.create(Components.entityList(Item.class, source).columns("name").idOf(Item::getName))
                .initial(() -> Optional.of(item)).lookup(id -> "one".equals(id) ? Optional.of(item) : Optional.empty())
                .header(value -> Components.materialHeader().headline(value.getName()).build())
                .panel("Details", value -> new Span("Explicit detail"));
    }

    private boolean containsDetail(Component component) {
        return component instanceof Span span && "Explicit detail".equals(span.getText())
                || component.getChildren().anyMatch(this::containsDetail);
    }

    private boolean containsHero(Component component) {
        return component instanceof HeroStrip || component.getChildren().anyMatch(this::containsHero);
    }

    private boolean containsMaterialHeader(Component component) {
        return component instanceof MaterialHeader || component.getChildren().anyMatch(this::containsMaterialHeader);
    }

    public static class Item {
        private String name = "one";
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
