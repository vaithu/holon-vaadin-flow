package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * An entity detail over a list that has no rows, to show what the detail screen does without data. It is not in the
 * menu; {@code e2e/entity-empty-states.spec.ts} opens it.
 */
@PageTitle("Empty entity detail")
@Route(value = "empty-entity-detail", layout = DemoMainLayout.class)
public final class EmptyEntityDetailView extends EntityDetailView<Supplier> {

    public EmptyEntityDetailView() {
        super(definition());
    }

    static EntityDetailBuilder<Supplier> definition() {
        return Components.entityDetail(EmptyEntityListView.definition())
                .lookup(id -> Optional.empty())
                .initial(Optional::empty)
                .panel("Details", s -> Components.keyValueList().asFields()
                        .addItem("City", s.getCity() == null ? "—" : s.getCity()));
    }
}
