package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Employee detail: Edit opens the page route, because the form has 10 or more fields. */
@PageTitle("Employee")
@Route(value = "form-mode-employee-detail", layout = DemoMainLayout.class)
public final class EmployeeDetailView extends EntityDetailView<DemoEmployee> {

    private final DemoStore<DemoEmployee> store;

    public EmployeeDetailView(DemoStore<DemoEmployee> store) {
        this.store = store;
    }

    @Override
    protected EntityDetailBuilder<DemoEmployee> define() {
        return Components.entityDetail(new EmployeesListView(store).define())
                .entityLookup(store::findById)
                .initialEntity(store::first)
                .masterHeading("Employees")
                .masterRowContent(e -> new MasterRow(e.fullName(), e.getDepartment(), "", null, "", null))
                .header(e -> Components.materialHeader()
                        .media(Components.avatar(e.fullName()).build())
                        .headline(e.fullName())
                        .build())
                .panel("Work", e -> Components.keyValueList().asFields()
                        .addItem("Title", String.valueOf(e.getJobTitle()))
                        .addItem("Department", String.valueOf(e.getDepartment()))
                        .addItem("Email", String.valueOf(e.getEmail())))
                .editFormDefinition(FormModeDemoConfig.employeeForm(store));
    }
}
