package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Driver;
import com.holonplatform.vaadin.flow.demo.data.service.DriverService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** One class for "New driver" and "Edit driver". Nine inputs, so it opens in a sheet. */
@PageTitle("Driver")
@Route(value = "drivers/form/:id?", layout = DemoMainLayout.class)
public final class DriverFormView extends EntityFormView<Driver> {

    private final DriverService service;

    public DriverFormView(DriverService service) {
        this.service = service;
    }

    @Override
    protected EntityFormDefinition<Driver> defineShared() {
        return EntityFormDefinition.of(Driver.class, Driver::new, form -> form
                        .entityLabel("driver")
                        .returnToList("Drivers", DriverListView.class)
                        .formStep("Who they are", "Name, contact and whether they are available",
                                s -> s.fields("name", "phone", "email")
                                        .choices("status", List.of(Driver.STATUS_ACTIVE, Driver.STATUS_ON_LEAVE,
                                                Driver.STATUS_SUSPENDED)))
                        .formStep("What they may drive", "Licence, dates and notes",
                                s -> s.fields("licenceNumber", "licenceExpiry", "hireDate", "notes")
                                        .choices("licenceClass", List.of("B", "C", "C1"))))
                .resource("drivers")
                .load(id -> service.findById(Long.parseLong(id)))
                .pages(DriverFormView.class, DriverFormView.class)
                .save(d -> {
                    service.save(d);
                    return null;
                });
    }
}
