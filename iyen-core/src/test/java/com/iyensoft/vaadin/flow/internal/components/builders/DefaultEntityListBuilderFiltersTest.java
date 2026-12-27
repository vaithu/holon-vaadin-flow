package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.query.QuerySort;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.provider.Query;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator.ListingOptions;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator.MasterOptions;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class DefaultEntityListBuilderFiltersTest {
    @Test
    void trailingBlocksAreOneLazyItemAfterTheLastRecordNotAnEndlessFooter() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            Member first = new Member();
            first.setName("First");
            Member second = new Member();
            second.setName("Second");
            Component list = Components.entityList(Member.class)
                    .rows((from, max, term, criteria, order) -> Stream.of(first, second).skip(from).limit(max))
                    .count(criteria -> 2)
                    .positionOf((it, term, criteria, order) -> it == first ? 0 : it == second ? 1 : null)
                    .on(DesktopListPresentation.<Member>builder().columns("name").build()).layout(layout -> layout.title().rows().add(() -> new Span("After rows"))).build();
            var feed = tree(list).filter(com.vaadin.flow.component.virtuallist.VirtualList.class::isInstance)
                    .map(component -> (com.vaadin.flow.component.virtuallist.VirtualList<?>) component).findFirst().orElseThrow();
            try (var entries = feed.getDataProvider().fetch(new Query<>(0, 20, java.util.List.of(), null, null))) {
                assertEquals(4, entries.count(), "Controls, two records, then the trailing block");
            }
            try (var entries = feed.getDataProvider().fetch(new Query<>(3, 20, java.util.List.of(), null, null))) {
                assertEquals(1, entries.count());
            }
            try (var entries = feed.getDataProvider().fetch(new Query<>(4, 20, java.util.List.of(), null, null))) {
                assertEquals(0, entries.count());
            }
        }
    }

    @Test
    void phoneFeedReservesTheFirstItemForControlsAndFetchesOnlyTheRequestedWindow() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            AtomicLong requestedOffset = new AtomicLong();
            AtomicLong requestedLimit = new AtomicLong();
            Component list = Components.entityList(Member.class)
                    .rows((from, max, term, criteria, order) -> {
                        requestedOffset.set(from);
                        requestedLimit.set(max);
                        return java.util.stream.IntStream.range(from, from + max)
                                .mapToObj(index -> {
                                    Member member = new Member();
                                    member.setName("Member " + index);
                                    return member;
                                });
                    })
                    .count(criteria -> 100_000)
                    .positionOf((it, term, criteria, order) -> null)
                    .on(DesktopListPresentation.<Member>builder().columns("name").build()).build();
            var feed = tree(list).filter(com.vaadin.flow.component.virtuallist.VirtualList.class::isInstance)
                    .map(component -> (com.vaadin.flow.component.virtuallist.VirtualList<?>) component).findFirst().orElseThrow();
            try (var entries = feed.getDataProvider().fetch(new Query<>(0, 20, java.util.List.of(), null, null))) {
                assertEquals(20, entries.count());
            }
            assertEquals(0, requestedOffset.get());
            assertEquals(20, requestedLimit.get(), "19 rows plus the bundle's one-row lookahead");
            try (var entries = feed.getDataProvider().fetch(new Query<>(501, 20, java.util.List.of(), null, null))) {
                assertEquals(20, entries.count());
            }
            assertEquals(500, requestedOffset.get());
            assertEquals(21, requestedLimit.get());
            assertFalse(feed.getDataCommunicator().isDefinedSize());
        }
    }

    @Test
    void mediaContentIsImmutableAndRejectsMissingRequiredFacts() {
        var metrics = new java.util.ArrayList<EntityListBuilder.MediaMetric>();
        metrics.add(new EntityListBuilder.MediaMetric("Price", "100"));
        var row = new EntityListBuilder.MediaRow("image.svg", "Item", null, null, null, metrics);
        metrics.clear();
        assertEquals(1, row.metrics().size());
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
                () -> row.metrics().clear());
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> new EntityListBuilder.MediaMetric("Price", null));
        org.junit.jupiter.api.Assertions.assertThrows(NullPointerException.class,
                () -> new EntityListBuilder.MediaRow(null, "Item", null, null, null, java.util.List.of()));
        var avatar = EntityListBuilder.MediaRow.avatar("AC", "Acme", "Lisbon", "Overdue",
                Highlight.AccentColor.ERROR,
                java.util.List.of(new EntityListBuilder.MediaMetric("Outstanding", "100",
                        Highlight.AccentColor.ERROR)));
        assertEquals("AC", avatar.initials());
        assertEquals(null, avatar.image());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new EntityListBuilder.MediaRow("image.svg", "Item", null, null, null,
                        java.util.List.of(), "AC"));
    }

    @Test
    void explicitCustomRendererReplacesMediaPresentation() {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            Component list = definition()
                    .on(PhoneListPresentation.<Member>builder()
                            .mediaRows(item -> new EntityListBuilder.MediaRow("image.svg", item.getName(),
                                    null, null, null, java.util.List.of()), EntityListBuilder.MediaPresentation.COVER)
                            .component(item -> new Span(item.getName())).build())
                    .build();
            assertFalse(tree(list).anyMatch(component -> component.getElement().getClassList().contains(CssClasses.CLASS_ENTITY_LIST_MEDIA)));
        }
    }

    @Test
    void phoneSortUsesExistingBoundedSourceButDesktopKeepsColumnOrder() {
        for (var mode : new ViewMode[]{ViewMode.MOBILE, ViewMode.DESKTOP}) {
            try (var modes = mockStatic(ViewModeContext.class)) {
                modes.when(ViewModeContext::getCurrent).thenReturn(mode);
                var nameOrder = com.holonplatform.core.property.StringProperty.create("name").desc();
                var requestedSort = new java.util.concurrent.atomic.AtomicReference<QuerySort>();
                var bundle = new java.util.concurrent.atomic.AtomicReference<ListingBundle<Member>>();
                var requestedLimit = new AtomicLong();
                Components.entityList(Member.class)
                        .rows((from, max, term, criteria, order) -> {
                            requestedSort.set(order);
                            requestedLimit.set(max);
                            return Stream.<Member>empty();
                        })
                        .count(criteria -> 100_000)
                        .positionOf((it, term, criteria, order) -> null)
                        .on(DesktopListPresentation.<Member>builder().columns("name").build())
                .resultLabel("members")
                .on(PhoneListPresentation.<Member>builder().sortOption("Name descending", nameOrder).build())
                        .listing(table -> table.withBuildPostProcessor(bundle::set)).build();
                try (var rows = bundle.get().grid().getDataProvider()
                        .fetch(new Query<>(0, 20, java.util.List.of(), null, null))) {
                    rows.toList();
                }
                assertEquals(mode.isMobile() ? nameOrder : null, requestedSort.get());
                assertTrue(requestedLimit.get() > 0 && requestedLimit.get() <= 100,
                        "The listing may prefetch a bounded page, not all 100,000 rows: " + requestedLimit.get());
            }
        }
    }

    private Stream<Component> tree(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(this::tree));
    }

    @Test
    void materialHeaderReceivesUnfilteredTotal() {
        var total = new AtomicLong(-1);
        definition().title("Members")
                .header(count -> {
                    total.set(count);
                    return Components.materialHeader().headline("Member directory").build();
                })
                .build();
        assertEquals(0, total.get());
    }

    @Test
    void refreshActionNotifiesAfterRenderingTheList() {
        try (var modes = mockStatic(ViewModeContext.class);
             var uiUtils = mockStatic(UIUtils.class, CALLS_REAL_METHODS)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.DESKTOP);
            uiUtils.when(() -> UIUtils.successNotification("List refreshed")).thenAnswer(invocation -> null);
            var renders = new AtomicLong();
            Component list = definition().header(count -> {
                renders.incrementAndGet();
                return Components.materialHeader().headline("Members").build();
            }).build();

            MaterialHeader header = tree(list).filter(MaterialHeader.class::isInstance)
                    .map(MaterialHeader.class::cast).findFirst().orElseThrow();
            header.getOverflowEntries().get(0).action().run();

            assertEquals(2, renders.get());
            uiUtils.verify(() -> UIUtils.successNotification("List refreshed"));
        }
    }

    @Test
    void standaloneListEnablesFiltersByDefault() {
        assertTrue(listHasFilters(true));
    }

    @Test
    void standaloneListCanDisableAdvancedFilters() {
        assertFalse(listHasFilters(false));
    }

    @Test
    void masterEnablesFiltersByDefault() {
        verify(master(true)).withFilterPanel();
    }

    @Test
    void masterCanDisableAdvancedFiltersWithoutDisablingSearch() {
        var listing = master(false);
        verify(listing, never()).withFilterPanel();
        verify(listing).search("Search members");
    }

    private boolean listHasFilters(boolean enabled) {
        var found = new AtomicBoolean();
        definition().advancedFilters(enabled).listing(table -> table.withBuildPostProcessor(
                bundle -> found.set(bundle.getFilterPanelOptional().isPresent()))).build();
        return found.get();
    }

    @SuppressWarnings("unchecked")
    private ListingOptions<Member> master(boolean enabled) {
        MasterOptions<Member> master = mock(MasterOptions.class, RETURNS_SELF);
        ListingOptions<Member> listing = mock(ListingOptions.class, RETURNS_SELF);
        doAnswer(invocation -> {
            invocation.<Consumer<ListingOptions<Member>>>getArgument(0).accept(listing);
            return master;
        }).when(master).listing(any());
        definition().advancedFilters(enabled).configureMasterPane(master);
        return listing;
    }

    private EntityListBuilder<Member> definition() {
        return Components.entityList(Member.class)
                .rows((from, max, term, criteria, order) -> Stream.<Member>empty())
                .count(criteria -> 0)
                .positionOf((it, term, criteria, order) -> null)
                .on(DesktopListPresentation.<Member>builder().columns("name").build()).searchPrompt("Search members");
    }

    public static class Member {
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
