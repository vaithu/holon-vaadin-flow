package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Employees: 12 fields, so "New employee" and "Edit" open a full page. */
@PageTitle("Employees")
@Route(value = "form-mode-employees", layout = DemoMainLayout.class)
public final class EmployeesListView extends EntityListView<DemoEmployee> {

    public EmployeesListView(DemoStore<DemoEmployee> store) {
        super(definition(store));
    }

    static EntityListBuilder<DemoEmployee> definition(DemoStore<DemoEmployee> store) {
        return Components.entityList(DemoEmployee.class, store)
                .route(EmployeesListView.class)
                .detail(EmployeeDetailView.class)
                .title("Employees")
                .filter("All", null)
                .columns("firstName", "lastName", "department", "city")
                .searchPrompt("Search employees…")
                .phoneRow(e -> new PhoneRow(UIUtils.initials(e.fullName()), e.fullName(), e.getDepartment(), "", null))
                .masterRow(e -> new MasterRow(e.fullName(), e.getDepartment(), "", null, "", null))
                .idOf(DemoEmployee::getId)
                .create("New employee", FormModeDemoConfig.employeeForm(store));
    }
}
