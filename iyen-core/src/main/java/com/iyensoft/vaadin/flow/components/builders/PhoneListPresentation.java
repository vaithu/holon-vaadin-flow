package com.iyensoft.vaadin.flow.components.builders;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.holonplatform.core.query.QuerySort;
import com.iyensoft.vaadin.flow.components.Kpis;
import com.vaadin.flow.component.Component;

/**
 * The phone presentation of an entity list: a scrolling feed of rows or cards, with a sort menu.
 *
 * @param <T> the entity type
 */
public final class PhoneListPresentation<T> implements ListPresentation<T> {

    private final List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget<T>>> options;

    private PhoneListPresentation(List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget<T>>> options) {
        this.options = List.copyOf(options);
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    @Override
    public void applyTo(com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget<T> list) {
        options.forEach(option -> option.accept(list));
    }

    public static final class Builder<T> {

        private final List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget<T>>> options = new ArrayList<>();

        private Builder() {
        }

        public Builder<T> row(Function<T, EntityListBuilder.PhoneRow> row) {
            return add(list -> list.phoneRow(row));
        }

        public Builder<T> component(Function<T, Component> row) {
            return add(list -> list.phoneComponent(row));
        }

        public Builder<T> mediaRows(Function<T, EntityListBuilder.MediaRow> row,
                                    EntityListBuilder.MediaPresentation presentation) {
            return add(list -> list.mediaRows(row, presentation));
        }

        public Builder<T> sortOption(String label, QuerySort sort) {
            return add(list -> list.sortOption(label, sort));
        }

        public Builder<T> stats(Supplier<Component> stats) {
            Objects.requireNonNull(stats);
            return add(list -> list.phoneStats(stats));
        }

        /** Statistics built from the figures declared with {@code kpi(...)} on the list builder. */
        public Builder<T> stats(Function<Kpis, Component> stats) {
            Objects.requireNonNull(stats);
            return add(list -> list.phoneStats(stats));
        }


        /**
         * Registers content for a named position in the shared list layout. Place it with
         * {@link EntityListBuilder.Layout#slot(String)}. The supplier is evaluated for each phone render only.
         * @param name the slot name
         * @param component supplies a fresh component
         * @return this
         */
        public Builder<T> slot(String name, Supplier<Component> component) {
            Objects.requireNonNull(name);
            Objects.requireNonNull(component);
            return add(list -> list.phoneSlot(name, component));
        }

        public Builder<T> tabBar(Consumer<MobileTabBarBuilder> tabs) {
            return add(list -> list.tabBar(tabs));
        }

        public PhoneListPresentation<T> build() {
            return new PhoneListPresentation<>(options);
        }

        private Builder<T> add(Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget<T>> option) {
            options.add(option);
            return this;
        }
    }
}
