package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Vehicle;
import com.holonplatform.vaadin.flow.demo.data.service.VehicleService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaMetric;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Fleet vehicles. No status field: the fuel type is the filter and the only tag. */
@PageTitle("Vehicles")
@Route(value = "vehicles", layout = DemoMainLayout.class)
public final class VehicleListView extends EntityListView<Vehicle> {

    static final String PERM_UPDATE = AccessPolicy.key("vehicles", AccessPolicy.UPDATE);

    public VehicleListView(VehicleService service) {
        super(definition(service));
    }

    static EntityListBuilder<Vehicle> definition(VehicleService service) {
        return Components.entityList(Vehicle.class, service)
                .route(VehicleListView.class)
                .detail(VehicleDetailView.class)
                .title("Vehicles")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Operations", IndexView.class),
                                new BreadcrumbsItem("Vehicles"))
                        .headline("Vehicles", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .filter("All", null)
                .filter("Diesel", VehicleService.FUEL.eq("Diesel"))
                .filter("Hybrid", VehicleService.FUEL.eq("Hybrid"))
                .filter("Electric", VehicleService.FUEL.eq("Electric"))
                .stats(() -> stats(service))
                .columns("plate", "make", "model", "fuelType")
                .searchPrompt("Search by plate, make or model…")
                .phoneSearchPrompt("Search vehicles")
                .mediaRows(v -> MediaRow.avatar(UIUtils.initials(v.title()), v.title(), v.getPlate(), null, null,
                        List.of(new MediaMetric("Year", String.valueOf(v.getModelYear())),
                                new MediaMetric("Mileage", UIUtils.formatUnits(v.getMileage() == null ? 0 : v.getMileage()) + " km"))),
                        MediaPresentation.THUMBNAIL)
                .resultLabel("vehicles")
                .sortOption("Plate", VehicleService.PLATE.asc())
                .sortOption("Make", VehicleService.MAKE.asc())
                .layout(l -> l.title().search().filters().caption().rows())
                .masterRow(v -> new MasterRow(v.title(), v.getPlate(), null, null, v.getFuelType(), null))
                .idOf(Vehicle::getId)
                .bulkAction(VaadinIcon.MAP_MARKER, "Move to Stockholm", v -> !"Stockholm".equals(v.getLocation()),
                        rows -> rows.forEach(v -> {
                            v.setLocation("Stockholm");
                            service.save(v);
                        }))
                .requires(PERM_UPDATE)
                .create("New vehicle", VehicleFormView.definition(service));
    }

    private static String summary(VehicleService s) {
        return count(s, "Diesel") + " diesel · " + count(s, "Hybrid") + " hybrid · " + count(s, "Electric")
                + " electric";
    }

    private static long count(VehicleService s, String fuel) {
        return s.count("VehicleService.FUEL.eq(" + fuel + ")", VehicleService.FUEL.eq(fuel));
    }

    private static Component stats(VehicleService s) {
        return Responsive.statRow(
                tile("All", String.valueOf(s.count(null)), "vehicles", null),
                tile("Diesel", String.valueOf(count(s, "Diesel")), "combustion", AccentColor.WARNING),
                tile("Hybrid", String.valueOf(count(s, "Hybrid")), "mixed drive", AccentColor.INFO),
                tile("Electric", String.valueOf(count(s, "Electric")), "zero emission", AccentColor.GREEN)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }
}
