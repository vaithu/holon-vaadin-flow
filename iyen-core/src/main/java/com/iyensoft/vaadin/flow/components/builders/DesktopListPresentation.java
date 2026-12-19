package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.property.PathProperty;
import com.iyensoft.vaadin.flow.components.Kpis;
import com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The desktop presentation of an entity list: a table with columns, optionally paired with a master pane.
 *
 * @param <T> the entity type
 */
public final class DesktopListPresentation<T> implements ListPresentation<T> {

    private final List<Consumer<EntityListPresentationTarget<T>>> options;

    private DesktopListPresentation(List<Consumer<EntityListPresentationTarget<T>>> options) {
        this.options = List.copyOf(options);
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    @Override
    public void applyTo(EntityListPresentationTarget<T> list) {
        options.forEach(option -> option.accept(list));
    }

    public static final class Builder<T> {

        private final List<Consumer<EntityListPresentationTarget<T>>> options = new ArrayList<>();

        private Builder() {
        }

        public Builder<T> columns(String... propertyNames) {
            return add(list -> list.columns(propertyNames));
        }

        public Builder<T> columns(List<? extends PathProperty<?>> properties) {
            return add(list -> list.columns(properties));
        }

        public Builder<T> columnHeader(String propertyName, String header) {
            return add(list -> list.columnHeader(propertyName, header));
        }

        public Builder<T> columnStyler(Consumer<List<? extends Grid.Column<T>>> styler) {
            return add(list -> list.columnStyler(styler));
        }

        public Builder<T> pageSize(int size) {
            return add(list -> list.pageSize(size));
        }

        public Builder<T> stats(Supplier<Component> stats) {
            Objects.requireNonNull(stats);
            return add(list -> list.desktopStats(stats));
        }

        /** Statistics built from the figures declared with {@code kpi(...)} on the list builder. */
        public Builder<T> stats(Function<Kpis, Component> stats) {
            Objects.requireNonNull(stats);
            return add(list -> list.desktopStats(stats));
        }


        /**
         * Registers content for a named position in the shared list layout. Place it with
         * {@link EntityListBuilder.Layout#slot(String)}. The supplier is evaluated for each desktop render only.
         * @param name the slot name
         * @param component supplies a fresh component
         * @return this
         */
        public Builder<T> slot(String name, Supplier<Component> component) {
            Objects.requireNonNull(name);
            Objects.requireNonNull(component);
            return add(list -> list.desktopSlot(name, component));
        }

        public DesktopListPresentation<T> build() {
            return new DesktopListPresentation<>(options);
        }

        private Builder<T> add(Consumer<EntityListPresentationTarget<T>> option) {
            options.add(option);
            return this;
        }
    }
}
