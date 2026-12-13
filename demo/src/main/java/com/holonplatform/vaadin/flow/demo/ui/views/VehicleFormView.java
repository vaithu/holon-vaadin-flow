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

    public VehicleFormView(VehicleService service) {
        super(definition(service));
    }

    static EntityFormDefinition<Vehicle> definition(VehicleService service) {
        return EntityFormDefinition.of(Vehicle.class, Vehicle::new, form -> form
                        .label("vehicle")
                        .list(VehicleListView.definition(service))
                        .step("Vehicle", "What it is",
                                s -> s.fields("plate", "make", "model", "modelYear")
                                        .choices("fuelType", List.of("Diesel", "Hybrid", "Electric", "Petrol")))
                        .step("Usage", "Who has it and where",
                                s -> s.fields("mileage", "assignedTo", "location"))
                        .step("Purchase", "What it cost",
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
