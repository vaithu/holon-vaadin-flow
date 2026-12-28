package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Page host of "New employee" (no id) and "Edit employee" (with an id): one class, one definition. */
@PageTitle("Employee")
@Route(value = "form-mode-employees/form/:id?", layout = DemoMainLayout.class)
public final class EmployeeFormView extends EntityFormView<DemoEmployee> {

    private final DemoStore<DemoEmployee> store;

    public EmployeeFormView(DemoStore<DemoEmployee> store) {
        this.store = store;
    }

    @Override
    protected EntityFormDefinition<DemoEmployee> defineShared() {
        return FormModeDemoConfig.employeeForm(store);
    }
}
