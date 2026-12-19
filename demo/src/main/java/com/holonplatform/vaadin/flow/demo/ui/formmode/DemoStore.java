package com.holonplatform.vaadin.flow.demo.ui.formmode;

import java.util.function.Function;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;

/**
 * A small in-memory source shared by the two form-mode demo entities, so that the demo needs no table. The text
 * filter is applied; the filter chips and the sort are not.
 *
 * @param <T> the entity
 */
public final class DemoStore<T> {

    private final List<T> rows = new ArrayList<>();
    private final AtomicLong sequence = new AtomicLong(1);
    private final Function<T, Long> id;
    private final BiConsumer<T, Long> assignId;
    private final Function<T, String> searchText;

    public DemoStore(Function<T, Long> id, BiConsumer<T, Long> assignId, Function<T, String> searchText) {
        this.id = id;
        this.assignId = assignId;
        this.searchText = searchText;
    }

    public synchronized T save(T entity) {
        if (id.apply(entity) == null) {
            assignId.accept(entity, sequence.getAndIncrement());
            rows.add(entity);
        } else {
            for (int i = 0; i < rows.size(); i++) {
                if (id.apply(rows.get(i)).equals(id.apply(entity))) {
                    rows.set(i, entity);
                }
            }
        }
        return entity;
    }

    public synchronized Optional<T> findById(String value) {
        return rows.stream().filter(r -> String.valueOf(id.apply(r)).equals(value)).findFirst();
    }

    public synchronized Optional<T> first() {
        return rows.stream().findFirst();
    }

    public synchronized Stream<T> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return matching(text).skip(offset).limit(limit).toList().stream();
    }

    public synchronized long count(QueryFilter filter) {
        return rows.size();
    }

    public synchronized Integer positionOf(T item, String text, QueryFilter filter, QuerySort sort) {
        int index = 0;
        for (T row : matching(text).toList()) {
            if (id.apply(row).equals(id.apply(item))) {
                return index;
            }
            index++;
        }
        return null;
    }

    private Stream<T> matching(String text) {
        Predicate<T> match = text == null || text.isBlank() ? r -> true
                : r -> searchText.apply(r).toLowerCase().contains(text.toLowerCase());
        return rows.stream().filter(match);
    }
}
