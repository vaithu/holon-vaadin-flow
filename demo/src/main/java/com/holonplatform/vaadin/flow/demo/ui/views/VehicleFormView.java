package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Vehicle;
import com.holonplatform.vaadin.flow.demo.data.service.VehicleService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** One class for "New vehicle" and "Edit vehicle". Eleven inputs, so it opens on a page. */
@PageTitle("Vehicle")
@Route(value = "vehicles/form/:id?", layout = DemoMainLayout.class)
public final class VehicleFormView extends EntityFormView<Vehicle> {

    private final VehicleService service;

    public VehicleFormView(VehicleService service) {
        this.service = service;
    }

    @Override
    protected EntityFormDefinition<Vehicle> defineShared() {
        return EntityFormDefinition.of(Vehicle.class, Vehicle::new, form -> form
                        .entityLabel("vehicle")
                        .returnToList("Vehicles", VehicleListView.class)
                        .formStep("Vehicle", "What it is",
                                s -> s.fields("plate", "make", "model", "modelYear")
                                        .choices("fuelType", List.of("Diesel", "Hybrid", "Electric", "Petrol")))
                        .formStep("Usage", "Who has it and where",
                                s -> s.fields("mileage", "assignedTo", "location"))
                        .formStep("Purchase", "What it cost",
                                s -> s.fields("purchaseDate", "purchasePrice", "notes")))
                .resource("vehicles")
                .load(id -> service.findById(Long.parseLong(id)))
                .pages(VehicleFormView.class, VehicleFormView.class)
                .save(v -> {
                    service.save(v);
                    return null;
                });
    }
}
