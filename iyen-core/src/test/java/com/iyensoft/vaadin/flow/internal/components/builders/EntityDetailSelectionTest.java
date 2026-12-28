package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.builders.DesktopDetailPresentation;
import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.builders.PhoneDetailPresentation;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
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
                var builder = definition().detailOnly().backLinkLabel("Back to roles").backAction(back::incrementAndGet);
            var detail = builder.build();
                assertTrue(containsDetail(detail));
                assertEquals(0, countComponents(detail,
                        MasterDetailLayout.class));
                assertEquals(0, countComponents(detail, com.vaadin.flow.component.grid.Grid.class));
                assertEquals(0, countComponents(detail, com.vaadin.flow.component.virtuallist.VirtualList.class));
                if (mode.isMobile()) {
                    clickBack(detail);
                    assertEquals(1, back.get());
                    assertTrue(containsDetail(detail));
                }
            }
        }
    }

    @Test
    void standaloneCanResolveARouteAfterBuildingWithoutAnInitialSelection() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            var builder = definition().initialEntity(Optional::empty).detailOnly();
            var detail = builder.build();
            assertFalse(containsDetail(detail));
            assertTrue(builder.openById("one"));
            assertTrue(containsDetail(detail));
            assertEquals(0, countComponents(detail, com.vaadin.flow.component.grid.Grid.class));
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
            var builder = definition()
                    .initialEntity(() -> Optional.of(one))
                    .entityLookup(id -> switch (id) {
                        case "one" -> Optional.of(one);
                        case "two" -> Optional.of(two);
                        default -> Optional.empty();
                    })
                    .tab("Private", item -> "one".equals(item.getName()), item -> new Span("Private content"))
                    .on(PhoneDetailPresentation.<Item>builder().tile(LucideIcon.EDIT, "Edit", item -> "one".equals(item.getName()), item -> {}).build())
                    ;
            var detail = builder.build();

            assertTrue(builder.openById("one"));
            assertEquals(2, findTabs(detail).getChildren().count());
            assertEquals(1, countComponents(detail, com.vaadin.flow.component.html.NativeButton.class));

            assertTrue(builder.openById("two"));
            assertNull(findTabs(detail));
            assertEquals(0, countComponents(detail, com.vaadin.flow.component.html.NativeButton.class));
        }
    }

    @Test
    void conditionalDesktopActionsAndDecisionsAreAddedOnlyForMatchingEntities() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            Item one = new Item();
            var permitted = new java.util.concurrent.atomic.AtomicBoolean(true);
            var builder = definition()
                    .initialEntity(() -> Optional.of(one))
                    .action("Edit", LucideIcon.EDIT, item -> permitted.get(), item -> {})
                    .action(ActionType.PRIMARY, "Publish", LucideIcon.CHECK, item -> permitted.get(), item -> {})
                    .on(DesktopDetailPresentation.<Item>builder().iconAction(LucideIcon.PRINTER, "Print", item -> permitted.get(), item -> {}).build())
                    .action(ActionType.DECISION, "Approve", LucideIcon.CHECK, null,
                            item -> permitted.get(), item -> {})
                    ;
            var detail = builder.build();

            assertTrue(builder.openById("one"));
            selectFirstDesktopItem(detail);
            assertEquals(1, buttonTextCount(detail, "Edit"));
            assertEquals(1, buttonTextCount(detail, "Publish"));
            assertEquals(1, buttonAriaLabelCount(detail, "Print"));
            assertEquals(1, buttonTextCount(detail, "Approve"));

            permitted.set(false);
            assertTrue(builder.openById("one"));
            selectFirstDesktopItem(detail);
            assertEquals(0, buttonTextCount(detail, "Edit"));
            assertEquals(0, buttonTextCount(detail, "Publish"));
            assertEquals(0, buttonAriaLabelCount(detail, "Print"));
            assertEquals(0, buttonTextCount(detail, "Approve"));
        }
    }

    @Test
    void inactiveTabContentIsDiscardedAndOverviewIsRebuiltOnlyOnReturn() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var overviewCalls = new java.util.concurrent.atomic.AtomicInteger();
            var tabCalls = new java.util.concurrent.atomic.AtomicInteger();
            var builder = definition()
                    .panel("Lazy overview", item -> {
                        overviewCalls.incrementAndGet();
                        return new Span("Overview payload");
                    })
                    .tab("History", item -> {
                        tabCalls.incrementAndGet();
                        return new Span("History payload");
                    });
            var detail = builder.build();
            assertTrue(builder.openById("one"));
            var tabs = findTabs(detail);
            int initial = overviewCalls.get();
            assertEquals(0, tabCalls.get());
            tabs.setSelectedIndex(1);
            assertEquals(initial, overviewCalls.get());
            assertEquals(1, tabCalls.get());
            assertEquals(0, textCount(detail, "Overview payload"));
            assertEquals(1, textCount(detail, "History payload"));
            tabs.setSelectedIndex(0);
            assertEquals(initial + 1, overviewCalls.get());
            assertEquals(0, textCount(detail, "History payload"));
            assertEquals(1, textCount(detail, "Overview payload"));
            tabs.setSelectedIndex(1);
            assertEquals(1, tabCalls.get(), "cached tab content is reused for the same item");
        }
    }

    @Test
    void changingSelectedEntityDiscardsContentsFromEveryPreviouslyOpenedTab() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            Item one = new Item();
            Item two = new Item();
            two.setName("two");
            var oldHistory = new AtomicReference<Span>();
            var oldInvoices = new AtomicReference<Span>();
            var builder = EntityDetailBuilder.create(Components.entityList(Item.class)
                    .rows((offset, limit, text, filter, sort) -> Stream.of(one, two).skip(offset).limit(limit))
                    .count(filter -> 2)
                    .positionOf((item, text, filter, sort) -> item == one ? 0 : item == two ? 1 : null)
                    .title("List-owned title")
                    .on(DesktopListPresentation.<Item>builder().columns("name").build())
                    .idOf(Item::getName))
                    .initialEntity(Optional::empty)
                    .entityLookup(id -> switch (id) {
                        case "one" -> Optional.of(one);
                        case "two" -> Optional.of(two);
                        default -> Optional.empty();
                    })
                    .tab("History", item -> {
                        Span content = new Span("History " + item.getName());
                        if (item == one) oldHistory.set(content);
                        return content;
                    })
                    .tab("Invoices", item -> {
                        Span content = new Span("Invoices " + item.getName());
                        if (item == one) oldInvoices.set(content);
                        return content;
                    });
            var detail = builder.build();
            var master = findMasterDetail(detail);

            master.dispatchSync(one);
            var tabs = findTabs(detail);
            tabs.setSelectedIndex(1);
            tabs.setSelectedIndex(2);
            assertTrue(oldHistory.get().getParent().isPresent());

            master.dispatchSync(two);

            assertTrue(oldHistory.get().getParent().isEmpty());
            assertTrue(oldInvoices.get().getParent().isEmpty());
            tabs.setSelectedIndex(1);
            assertEquals(1, textCount(detail, "History two"));
            assertEquals(0, textCount(detail, "History one"));
        }
    }

    @SuppressWarnings("unchecked")
    private <T> MasterDetailLayout<T> findMasterDetail(Component component) {
        if (component instanceof MasterDetailLayout<?> master) {
            return (MasterDetailLayout<T>) master;
        }
        return component.getChildren().map(this::<T>findMasterDetail)
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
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
            var builder = definition()
                    .coverMedia(item -> new Span("Cover " + item.getName()))
                    .detailFooter(item -> new Span("Actions " + item.getName()));
            var detail = builder.build();
            assertTrue(builder.openById("one"));
            for (var mode : new ViewMode[]{ViewMode.DESKTOP, ViewMode.MOBILE, ViewMode.DESKTOP}) {
                modes.when(ViewModeContext::getCurrent).thenReturn(mode);
                bindings.get(detail).accept(mode);
                if (!mode.isMobile()) {
                    var master = (MasterDetailLayout<?>)
                            detail.getChildren().findFirst().orElseThrow();
                    master.selectFirst(mode);
                }
                assertEquals(1, textCount(detail, "Cover one"));
                assertEquals(1, textCount(detail, "Actions one"));
                assertTrue(containsDetail(detail));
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
        var master = (MasterDetailLayout<?>)
                component.getChildren().findFirst().orElseThrow();
        master.selectFirst(ViewMode.DESKTOP);
    }

    @Test
    void declaredHeroStripIsRenderedInThePhoneDetail() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var definition = definition().heroStrip(item -> Components.heroStrip()
                    .header(header -> header.name(item.getName())).build());
            var detail = definition.build();

            assertTrue(definition.openById("one"));
            assertTrue(containsHero(detail));
        }
    }

    @Test
    void defaultPhoneScreenStillStartsWithList() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var view = definition().build();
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
            var builder = definition();
            var detail = builder.build();
            assertTrue(builder.openById("one"));
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            bindings.get(detail).accept(ViewMode.MOBILE);
            assertTrue(containsDetail(detail));
        }
    }

    @Test
    void embeddedSelectionDoesNotBypassLookupAuthorization() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            var definition = definition().entityLookup(id -> { throw new SecurityException("Denied"); });
            assertThrows(SecurityException.class, () -> new EntityDetailView<>(definition, "one") {});
        }
    }

    @Test
    void masterPaneTitleComesFromDetailDefinition() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            var builder = definition().masterHeading("Detail-owned title");
            var detail = builder.build();

            assertTrue(builder.openById("one"));
            assertEquals(1, elementTextCount(detail, "Detail-owned title"));
            assertEquals(0, elementTextCount(detail, "List-owned title"));
        }
    }

    private EntityDetailBuilder<Item> definition() {
        Item item = new Item();
        return EntityDetailBuilder.create(Components.entityList(Item.class)
                .rows((offset, limit, text, filter, sort) -> offset == 0 ? Stream.of(item) : Stream.<Item>empty())
                .count(filter -> 1)
                .positionOf((it, text, filter, sort) -> 0)
                .title("List-owned title")
                .on(DesktopListPresentation.<Item>builder()
                        .columns("name").build()).idOf(Item::getName))
                .initialEntity(() -> Optional.of(item)).entityLookup(id -> "one".equals(id) ? Optional.of(item) : Optional.empty())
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

    private long elementTextCount(Component component, String text) {
        return (text.equals(component.getElement().getText()) ? 1 : 0)
                + component.getChildren().mapToLong(child -> elementTextCount(child, text)).sum();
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
