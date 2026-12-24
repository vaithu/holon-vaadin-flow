package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Vehicle;
import com.holonplatform.vaadin.flow.demo.data.service.VehicleService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaMetric;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Fleet vehicles. No status field: the fuel type is the filter and the only tag. */
@PageTitle("Vehicles")
@Route(value = "vehicles", layout = DemoMainLayout.class)
public final class VehicleListView extends EntityListView<Vehicle> {

    static final String PERM_UPDATE = AccessPolicy.key("vehicles", AccessPolicy.UPDATE);

    private final VehicleService service;

    public VehicleListView(VehicleService service) {
        this.service = service;
    }

    @Override
    protected EntityListBuilder<Vehicle> define() {
        return Components.entityList(Vehicle.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(VehicleListView.class)
                .detail(VehicleDetailView.class)
                .title("Vehicles")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Operations", IndexView.class),
                                new BreadcrumbsItem("Vehicles"))
                        .headline("Vehicles", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .chips("All", null)
                .chips("Diesel", VehicleService.FUEL.eq("Diesel"))
                .chips("Hybrid", VehicleService.FUEL.eq("Hybrid"))
                .chips("Electric", VehicleService.FUEL.eq("Electric"))
                .on(DesktopListPresentation.<Vehicle>builder()
                    .stats(() -> stats(service))
                    .columns("plate", "make", "model", "fuelType")
                .build())

                .searchPrompt("Search by plate, make or model…")

                .on(PhoneListPresentation.<Vehicle>builder()
                    .mediaRows(v -> MediaRow.avatar(UIUtils.initials(v.title()), v.title(), v.getPlate(), null, null,
                        List.of(new MediaMetric("Year", String.valueOf(v.getModelYear())),
                                new MediaMetric("Mileage", UIUtils.formatUnits(v.getMileage() == null ? 0 : v.getMileage()) + " km"))),
                        MediaPresentation.THUMBNAIL)
                    .sortOption("Plate", VehicleService.PLATE.asc())
                    .sortOption("Make", VehicleService.MAKE.asc())
                .build())
                .resultLabel("vehicles")

                .layout(l -> l.title().search().filters().caption().rows())

                .idOf(Vehicle::getId)
                .bulkAction(LucideIcon.MAP_PIN, "Move to Stockholm", v -> !"Stockholm".equals(v.getLocation()),
                        rows -> rows.forEach(v -> {
                            v.setLocation("Stockholm");
                            service.save(v);
                        }))
                .requires(PERM_UPDATE)
                .create("New vehicle", new VehicleFormView(service).defineShared());
    }

    private static String summary(VehicleService s) {
        var counts = s.fuelCounts();
        return counts.of("Diesel") + " diesel · " + counts.of("Hybrid") + " hybrid · " + counts.of("Electric")
                + " electric";
    }

    private static Component stats(VehicleService s) {
        var counts = s.fuelCounts();
        return Responsive.statRow(
                tile("All", String.valueOf(counts.total()), "vehicles", null),
                tile("Diesel", String.valueOf(counts.of("Diesel")), "combustion", AccentColor.WARNING),
                tile("Hybrid", String.valueOf(counts.of("Hybrid")), "mixed drive", AccentColor.INFO),
                tile("Electric", String.valueOf(counts.of("Electric")), "zero emission", AccentColor.GREEN)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }
}
