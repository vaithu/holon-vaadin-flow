package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Vehicle;
import com.holonplatform.vaadin.flow.demo.data.service.VehicleService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Vehicle detail: Overview (hero and panels) and Activity tabs; Edit navigates to the form page. */
@PageTitle("Vehicle")
@Route(value = "vehicles-detail", layout = DemoMainLayout.class)
public final class VehicleDetailView extends EntityDetailView<Vehicle> {

    private final VehicleService service;

    public VehicleDetailView(VehicleService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Vehicle> define() {
        return Components.entityDetail(new VehicleListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Vehicles")
                .masterRowContent(v -> new MasterRow(v.title(), v.getPlate(), null, null, v.getFuelType(), null))
                .breadcrumbPrefix(new BreadcrumbsItem("Operations", IndexView.class),
                        new BreadcrumbsItem("Vehicles", VehicleListView.class))
                .header(v -> Components.materialHeader()
                        .media(Components.avatar(v.title()).build())
                        .headline(v.title())
                        .subtitle(new Span(v.getPlate() + " · " + v.getModelYear()))
                        .tags(Components.statusBadge(v.getFuelType()))
                        .build())
                .heroStrip(VehicleDetailView::hero)
                .panel("Vehicle", v -> Components.keyValueList().asFields()
                        .addItem("Plate", display(v.getPlate()))
                        .addItem("Make", display(v.getMake()))
                        .addItem("Model", display(v.getModel()))
                        .addItem("Year", display(v.getModelYear()))
                        .addItem("Fuel type", display(v.getFuelType())))
                .panel("Assignment", v -> Components.keyValueList().asFields()
                        .addItem("Assigned to", display(v.getAssignedTo()))
                        .addItem("Location", display(v.getLocation()))
                        .addItem("Notes", display(v.getNotes())))
                .overviewTabLabel("Overview")
                .tab("Activity", VehicleDetailView::activity)
                .editFormDefinition(new VehicleFormView(service).defineShared());
    }

    private static HeroStrip hero(Vehicle v) {
        return Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                .cells(List.of(
                        new HeroStrip.Cell("Mileage", UIUtils.formatUnits(v.getMileage() == null ? 0 : v.getMileage())
                                + " km", null, false, HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Year", String.valueOf(v.getModelYear()), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Purchased", UIUtils.formatDateShort(v.getPurchaseDate()), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Price", UIUtils.formatMoneyWhole(v.getPurchasePrice(), "EUR"), null, false,
                                HeroStrip.ValueVariant.DEFAULT)))
                .build();
    }

    private static KeyValueList activity(Vehicle v) {
        return Components.keyValueList().asFields()
                .addItem("Assigned to", display(v.getAssignedTo()))
                .addItem("Purchase date", UIUtils.formatDate(v.getPurchaseDate()))
                .addItem("Purchase price", UIUtils.formatMoney(v.getPurchasePrice(), "EUR"));
    }

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }
}
