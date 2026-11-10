package com.iyensoft.vaadin.flow.components;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Immutable, serializable snapshot of the user-editable arrangement of a {@link Dashboard}: item
 * order, section membership, widget spans and the items the user removed.
 *
 * <p>Items are identified by their {@link DashboardWidget#setItemKey(String) item key}, never by
 * component identity or title, so a snapshot can be stored (database, user preferences, JSON) and
 * applied to a freshly built dashboard in a later session:
 *
 * <pre>{@code
 * // build the full catalog of widgets in code, then apply the user's arrangement
 * repository.find(userId, "sales").ifPresent(dashboard::setLayout);
 * dashboard.addItemMovedListener(e -> repository.save(userId, "sales", dashboard.getLayout()));
 * }</pre>
 *
 * <p>Restoring is tolerant to catalog changes (see {@link Dashboard#setLayout(DashboardLayout)}):
 * unknown keys are ignored, keys listed in {@link #removed()} stay removed, and items the snapshot
 * does not mention (for example widgets added in a newer release) are kept.
 *
 * <p>The record components are plain lists, sets, strings and numbers, so the type maps directly to
 * JSON with Jackson or to Java serialization.
 *
 * @param items the top-level items in display order
 * @param removed the keys of items the user removed
 *
 * @see Dashboard#getLayout()
 * @see Dashboard#setLayout(DashboardLayout)
 */
public record DashboardLayout(List<Item> items, Set<String> removed) implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final DashboardLayout EMPTY = new DashboardLayout(List.of(), Set.of());

    /**
     * Validates and defensively copies the components.
     *
     * @throws IllegalArgumentException if an item key is used more than once
     */
    public DashboardLayout {
        items = items == null ? List.of() : List.copyOf(items);
        removed = removed == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(removed));
        Set<String> keys = new HashSet<>();
        items.stream().flatMap(item -> Stream.concat(Stream.of(item), item.widgets().stream()))
                .forEach(item -> {
                    if (!keys.add(item.key())) {
                        throw new IllegalArgumentException("Duplicate dashboard item key: " + item.key());
                    }
                });
    }

    /** Creates a layout with the given top-level items and no removed keys. */
    public DashboardLayout(List<Item> items) {
        this(items, Set.of());
    }

    /** Creates a layout with the given top-level items and no removed keys. */
    public static DashboardLayout of(Item... items) {
        return new DashboardLayout(Arrays.asList(items));
    }

    /** Returns an empty layout. */
    public static DashboardLayout empty() {
        return EMPTY;
    }

    /**
     * Returns a copy of this layout with the given removed keys.
     *
     * @param removedKeys keys of items that must stay removed when the layout is applied
     * @return a new layout
     */
    public DashboardLayout withRemoved(Collection<String> removedKeys) {
        return new DashboardLayout(items, removedKeys == null ? Set.of() : new LinkedHashSet<>(removedKeys));
    }

    /**
     * Finds an item by key, at the top level or inside a section.
     *
     * @param key the item key
     * @return the item, if present
     */
    public Optional<Item> find(String key) {
        return items.stream()
                .flatMap(item -> Stream.concat(Stream.of(item), item.widgets().stream()))
                .filter(item -> item.key().equals(key))
                .findFirst();
    }

    /**
     * A widget or section entry.
     *
     * @param key the item key (not blank)
     * @param section whether this entry describes a {@link DashboardSection}
     * @param colspan the widget column span (&gt;= 1, {@code 1} for sections)
     * @param rowspan the widget row span (&gt;= 1, {@code 1} for sections)
     * @param widgets the section widgets in display order (empty for widgets)
     */
    public record Item(String key, boolean section, int colspan, int rowspan, List<Item> widgets)
            implements Serializable {

        private static final long serialVersionUID = 1L;

        /**
         * Validates the entry.
         *
         * @throws IllegalArgumentException if the key is blank, a span is lower than 1, a widget
         *         has nested widgets or a section contains another section
         */
        public Item {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Dashboard item key must be not blank");
            }
            if (colspan < 1 || rowspan < 1) {
                throw new IllegalArgumentException("Spans of item '" + key + "' must be >= 1, got "
                        + colspan + " x " + rowspan);
            }
            widgets = widgets == null ? List.of() : List.copyOf(widgets);
            if (!section && !widgets.isEmpty()) {
                throw new IllegalArgumentException("Widget item '" + key + "' cannot contain widgets");
            }
            if (widgets.stream().anyMatch(Item::section)) {
                throw new IllegalArgumentException("Sections cannot be nested (in section '" + key + "')");
            }
        }

        /** Creates a widget entry. */
        public static Item widget(String key, int colspan, int rowspan) {
            return new Item(key, false, colspan, rowspan, List.of());
        }

        /** Creates a section entry with the given widget entries. */
        public static Item section(String key, List<Item> widgets) {
            return new Item(key, true, 1, 1, widgets);
        }

        /** Creates a section entry with the given widget entries. */
        public static Item section(String key, Item... widgets) {
            return section(key, Arrays.asList(widgets));
        }
    }
}
