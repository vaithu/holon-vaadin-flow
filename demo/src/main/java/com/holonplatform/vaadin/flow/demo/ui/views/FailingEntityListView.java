package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import java.util.stream.Stream;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * An entity list over a data source that always fails, to show the load-error state. It is not in the menu;
 * {@code e2e/entity-error-states.spec.ts} opens it.
 */
@PageTitle("Failing entity list")
@Route(value = "failing-entities", layout = DemoMainLayout.class)
public final class FailingEntityListView extends EntityListView<Supplier> {

    private static Stream<Supplier> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        throw new IllegalStateException("503");
    }

    private static long count(QueryFilter filter) {
        throw new IllegalStateException("503");
    }

    @Override
    protected EntityListBuilder<Supplier> define() {
        return Components.entityList(Supplier.class)
                .rows(FailingEntityListView::fetch)
                .count(FailingEntityListView::count)
                .positionOf((item, text, filter, sort) -> null)
                .route(FailingEntityListView.class)
                .title("Contacts")
                .errorDetail(error -> "GET /v1/contacts → " + error.getMessage())
                .on(DesktopListPresentation.<Supplier>builder().columns("name", "city").build())
                .on(PhoneListPresentation.<Supplier>builder().row(s -> new PhoneRow("C", s.getName(), s.getCity(), "", null)).build())
                .idOf(Supplier::getId);
    }
}
