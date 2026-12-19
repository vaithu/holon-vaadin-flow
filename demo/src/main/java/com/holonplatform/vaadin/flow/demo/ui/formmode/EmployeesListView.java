package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Employees: 12 fields, so "New employee" and "Edit" open a full page. */
@PageTitle("Employees")
@Route(value = "form-mode-employees", layout = DemoMainLayout.class)
public final class EmployeesListView extends EntityListView<DemoEmployee> {

    private final DemoStore<DemoEmployee> store;

    public EmployeesListView(DemoStore<DemoEmployee> store) {
        this.store = store;
    }

    @Override
    protected EntityListBuilder<DemoEmployee> define() {
        return Components.entityList(DemoEmployee.class)
                .rows(store::fetch)
                .count(store::count)
                .positionOf(store::positionOf)
                .route(EmployeesListView.class)
                .detail(EmployeeDetailView.class)
                .title("Employees")
                .chips("All", null)
                .on(DesktopListPresentation.<DemoEmployee>builder()
                    .columns("firstName", "lastName", "department", "city")
                .build())
                .searchPrompt("Search employees…")
                .on(PhoneListPresentation.<DemoEmployee>builder()
                    .row(e -> new PhoneRow(UIUtils.initials(e.fullName()), e.fullName(), e.getDepartment(), "", null))
                .build())

                .idOf(DemoEmployee::getId)
                .create("New employee", FormModeDemoConfig.employeeForm(store));
    }
}
