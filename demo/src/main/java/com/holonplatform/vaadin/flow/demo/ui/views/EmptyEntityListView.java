package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import java.util.stream.Stream;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.holonplatform.vaadin.flow.demo.data.service.SupplierService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * An entity list over a data source that has no rows, to show the empty state of the entity screens. It is not in
 * the menu; {@code e2e/entity-empty-states.spec.ts} opens it.
 */
@PageTitle("Empty entity list")
@Route(value = "empty-entities", layout = DemoMainLayout.class)
public final class EmptyEntityListView extends EntityListView<Supplier> {

    private static Stream<Supplier> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return Stream.empty();
    }

    private static long count(QueryFilter filter) {
        return 0;
    }

    /** Shared with {@link EmptyEntityDetailView}. */
    @Override
    protected EntityListBuilder<Supplier> define() {
        return Components.entityList(Supplier.class)
                .rows(EmptyEntityListView::fetch)
                .count(EmptyEntityListView::count)
                .positionOf((item, text, filter, sort) -> null)
                .route(EmptyEntityListView.class)
                .detail(EmptyEntityDetailView.class)
                .title("Widgets")
                .create("New widget", SuppliersNewView.class)
                .chips("All", null)
                .chips("Active", SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE))
                .on(DesktopListPresentation.<Supplier>builder().columns("name", "city").build())
                .on(PhoneListPresentation.<Supplier>builder().row(s -> new PhoneRow("W", s.getName(), s.getCity(), "", null)).build())
                .idOf(Supplier::getId);
    }
}
