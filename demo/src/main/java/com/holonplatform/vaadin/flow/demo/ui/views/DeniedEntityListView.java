package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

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
 * An entity list the current user may not see, to show the no-access state. It is not in the menu;
 * {@code e2e/entity-error-states.spec.ts} opens it.
 */
@PageTitle("Denied entity list")
@Route(value = "denied-entities", layout = DemoMainLayout.class)
public final class DeniedEntityListView extends EntityListView<Supplier> {

    private final SupplierService service;

    public DeniedEntityListView(SupplierService service) {
        this.service = service;
    }

    @Override
    protected EntityListBuilder<Supplier> define() {
        return Components.entityList(Supplier.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(DeniedEntityListView.class)
                .title("Contacts")
                .accessRequires("restricted:contacts",  "scope=all_contacts · missing")
                .on(DesktopListPresentation.<Supplier>builder().columns("name", "city").build())
                .on(PhoneListPresentation.<Supplier>builder().row(s -> new PhoneRow("C", s.getName(), s.getCity(), "", null)).build())
                .idOf(Supplier::getId);
    }
}
