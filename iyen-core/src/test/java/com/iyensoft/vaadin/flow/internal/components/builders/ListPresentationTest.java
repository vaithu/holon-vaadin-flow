package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;

class ListPresentationTest {

    @Test
    void eachDeviceRendersOnlyItsOwnPresentation() {
        assertEquals("desktop", statsText(ViewMode.DESKTOP));
        assertEquals("phone", statsText(ViewMode.MOBILE));
    }

    @Test
    void anotherDeviceKeepsItsPresentationUntouchedByTheFirst() {
        var list = list().on(DesktopListPresentation.<Member>builder().stats(() -> new Span("desktop")).build());
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(ViewMode.MOBILE);
            assertFalse(tree(list.build()).anyMatch(c -> c instanceof Span s && "desktop".equals(s.getText())),
                    "a desktop-only option must not appear on a phone");
        }
    }

    @Test
    void namedSlotsRenderForTheirDeviceInSharedLayoutOrder() {
        var list = list()
                .on(DesktopListPresentation.<Member>builder()
                        .slot("first", () -> new Span("desktop-first"))
                        .stats(() -> new Span("desktop-stats"))
                        .slot("last", () -> new Span("desktop-last"))
                        .build())
                .on(PhoneListPresentation.<Member>builder()
                        .slot("first", () -> new Span("phone-first"))
                        .stats(() -> new Span("phone-stats"))
                        .slot("last", () -> new Span("phone-last"))
                        .build())
                .layout(layout -> layout.slot("first").stats().slot("last").rows());

        assertEquals(List.of("desktop-first", "desktop-stats", "desktop-last"),
                slotLabels(list, ViewMode.DESKTOP));
        assertEquals(List.of("phone-first", "phone-stats", "phone-last"),
                slotLabels(list, ViewMode.MOBILE));
    }

    @Test
    void aSlotWithoutContentForTheActiveDeviceIsOmitted() {
        var desktopSlotCreated = new AtomicInteger();
        var list = list()
                .on(DesktopListPresentation.<Member>builder()
                        .slot("desktop-only", () -> {
                            desktopSlotCreated.incrementAndGet();
                            return new Span("desktop-only");
                        })
                        .build())
                .layout(layout -> layout.slot("desktop-only").rows());

        assertEquals(List.of("desktop-only"), slotLabels(list, ViewMode.DESKTOP));
        assertEquals(1, desktopSlotCreated.get());
        assertTrue(slotLabels(list, ViewMode.MOBILE).isEmpty());
        assertEquals(1, desktopSlotCreated.get());
    }

    @Test
    void phoneSortOptionsReachThePhoneFeedOnly() {
        var order = com.holonplatform.core.property.StringProperty.create("count").desc();
        var requested = new java.util.concurrent.atomic.AtomicReference<QuerySort>();
        for (var mode : new ViewMode[] { ViewMode.MOBILE, ViewMode.DESKTOP }) {
            requested.set(null);
            try (var modes = mockStatic(ViewModeContext.class)) {
                modes.when(ViewModeContext::getCurrent).thenReturn(mode);
                var bundle = new java.util.concurrent.atomic.AtomicReference<
                        ListingBundle<Member>>();
                Components.entityList(Member.class).rows((offset, limit, text, filter, sort) -> {
                    requested.set(sort);
                    return Stream.empty();
                }).count(filter -> 0).positionOf((item, text, filter, sort) -> null)
                        .on(PhoneListPresentation.<Member>builder().sortOption("Name descending", order).build())
                        .on(DesktopListPresentation.<Member>builder().columns("count").build())
                        .listing(table -> table.withBuildPostProcessor(bundle::set)).build();
                try (var rows = bundle.get().grid().getDataProvider()
                        .fetch(new com.vaadin.flow.data.provider.Query<>(0, 20, java.util.List.of(), null, null))) {
                    rows.toList();
                }
                assertTrue(mode.isMobile() ? requested.get() == order : requested.get() == null);
            }
        }
    }

    private String statsText(ViewMode mode) {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(mode);
            Component page = list()
                    .on(DesktopListPresentation.<Member>builder().stats(() -> new Span("desktop")).build())
                    .on(PhoneListPresentation.<Member>builder().stats(() -> new Span("phone")).build()).build();
            return tree(page).filter(c -> c instanceof Span s && ("desktop".equals(s.getText()) || "phone".equals(s.getText())))
                    .map(c -> ((Span) c).getText()).findFirst().orElse(null);
        }
    }

    private List<String> slotLabels(EntityListBuilder<Member> list, ViewMode mode) {
        try (var modes = mockStatic(ViewModeContext.class)) {
            modes.when(ViewModeContext::getCurrent).thenReturn(mode);
            return tree(list.build())
                    .filter(c -> c instanceof Span span && (span.getText().startsWith("desktop-")
                            || span.getText().startsWith("phone-")))
                    .map(c -> ((Span) c).getText())
                    .toList();
        }
    }

    private EntityListBuilder<Member> list() {
        return Components.entityList(Member.class)
                .rows((offset, limit, text, filter, sort) -> Stream.<Member>empty()).count(filter -> 0)
                .positionOf((item, text, filter, sort) -> null)
                .on(DesktopListPresentation.<Member>builder().columns("count").build());
    }

    private Stream<Component> tree(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(this::tree));
    }

    public static class Member {
        private Integer count;

        public Integer getCount() {
            return count;
        }

        public void setCount(Integer count) {
            this.count = count;
        }
    }
}
