package com.iyensoft.vaadin.flow.internal.components.builders;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QuerySort;
import com.iyensoft.vaadin.flow.components.Kpis;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.builders.MobileTabBarBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;

/** Internal target for options applied by entity-list device presentations. */
public interface EntityListPresentationTarget<T> {

    EntityListPresentationTarget<T> columns(String... propertyNames);

    EntityListPresentationTarget<T> columns(List<? extends PathProperty<?>> properties);

    EntityListPresentationTarget<T> columnHeader(String propertyName, String header);

    EntityListPresentationTarget<T> columnStyler(Consumer<List<? extends Grid.Column<T>>> styler);

    EntityListPresentationTarget<T> pageSize(int size);

    EntityListPresentationTarget<T> phoneRow(Function<T, PhoneRow> row);

    EntityListPresentationTarget<T> phoneComponent(Function<T, Component> row);

    EntityListPresentationTarget<T> mediaRows(Function<T, MediaRow> row, MediaPresentation presentation);

    EntityListPresentationTarget<T> sortOption(String label, QuerySort sort);

    EntityListPresentationTarget<T> desktopStats(Supplier<Component> stats);

    EntityListPresentationTarget<T> phoneStats(Supplier<Component> stats);

    EntityListPresentationTarget<T> desktopStats(Function<Kpis, Component> stats);

    EntityListPresentationTarget<T> phoneStats(Function<Kpis, Component> stats);


    EntityListPresentationTarget<T> desktopSlot(String name, Supplier<Component> component);

    EntityListPresentationTarget<T> phoneSlot(String name, Supplier<Component> component);

    EntityListPresentationTarget<T> tabBar(Consumer<MobileTabBarBuilder> tabs);
}