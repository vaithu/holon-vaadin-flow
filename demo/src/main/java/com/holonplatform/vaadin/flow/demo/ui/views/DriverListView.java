package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.Map;

import com.holonplatform.vaadin.flow.demo.data.entity.Driver;
import com.holonplatform.vaadin.flow.demo.data.service.DriverService;
import com.holonplatform.vaadin.flow.demo.data.service.GroupedCounts;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.IconBadge;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaMetric;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaPresentation;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MediaRow;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.iyensoft.vaadin.flow.utils.Font;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Drivers of company vehicles. The status tone map is declared once here and reused by detail and form. */
@PageTitle("Drivers")
@Route(value = "drivers", layout = DemoMainLayout.class)
public final class DriverListView extends EntityListView<Driver> {

    /** One status-to-colour declaration for pill, badge and tag. The neutral status has no entry on purpose. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(Driver.STATUS_ON_LEAVE, AccentColor.INFO,
            Driver.STATUS_SUSPENDED, AccentColor.ERROR);
    static final String PERM_UPDATE = AccessPolicy.key("drivers", AccessPolicy.UPDATE);

    private final DriverService service;

    public DriverListView(DriverService service) {
        this.service = service;
    }

    @Override
    protected EntityListBuilder<Driver> define() {
        return Components.entityList(Driver.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(DriverListView.class)
                .detail(DriverDetailView.class)
                .title("Drivers")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Operations", IndexView.class),
                                new BreadcrumbsItem("Drivers"))
                        .headline("Drivers", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .chips("All", null)
                .chips(Driver.STATUS_ACTIVE, DriverService.STATUS.eq(Driver.STATUS_ACTIVE))
                .chips(Driver.STATUS_ON_LEAVE, DriverService.STATUS.eq(Driver.STATUS_ON_LEAVE))
                .chips(Driver.STATUS_SUSPENDED, DriverService.STATUS.eq(Driver.STATUS_SUSPENDED))
                .on(DesktopListPresentation.<Driver>builder()
                        .stats(() -> stats(service))
                        .columns("name", "licenceNumber", "licenceClass", "status")
                        .build())
                .searchPrompt("Search drivers")
                .on(PhoneListPresentation.<Driver>builder()
                        .mediaRows(d -> MediaRow.avatar(UIUtils.initials(d.getName()), d.getName(),
                                d.getLicenceNumber(), d.getStatus(), STATUS_TONES.get(d.getStatus()),
                                List.of(new MediaMetric("Class", d.getLicenceClass()),
                                        new MediaMetric("Expires", UIUtils.formatDateShort(d.getLicenceExpiry())))),
                                MediaPresentation.THUMBNAIL)
                        .sortOption("Name", DriverService.NAME.asc())
                        .sortOption("Licence", DriverService.LICENCE.asc())
                        .build())
                .resultLabel("drivers")
                .layout(l -> l.title().stats().search().filters().caption().rows())
                .idOf(Driver::getId)
                .statusTones(Driver::getStatus, STATUS_TONES)
                .bulkAction(LucideIcon.PAUSE, "Put on leave", d -> Driver.STATUS_ACTIVE.equals(d.getStatus()),
                        rows -> rows.forEach(d -> {
                            d.setStatus(Driver.STATUS_ON_LEAVE);
                            service.save(d);
                        }))
                .requires(PERM_UPDATE)
                .create("New driver", new DriverFormView(service).defineShared());
    }

    private static String summary(DriverService s) {
        GroupedCounts counts = s.statusCounts();
        return counts.of(Driver.STATUS_ACTIVE) + " active · " + counts.of(Driver.STATUS_ON_LEAVE) + " on leave · "
                + counts.of(Driver.STATUS_SUSPENDED) + " suspended";
    }

    private static Component stats(DriverService s) {
        GroupedCounts counts = s.statusCounts();
        long total = counts.total();
        return Responsive.statRow(
                tile("Drivers", total, "registered", AccentColor.PURPLE, LucideIcon.USERS, Alert.Variant.INFO),
                tile(Driver.STATUS_ACTIVE, counts.of(Driver.STATUS_ACTIVE),
                        share(counts.of(Driver.STATUS_ACTIVE), total), AccentColor.GREEN, LucideIcon.CHECK_CIRCLE,
                        Alert.Variant.SUCCESS),
                tile(Driver.STATUS_ON_LEAVE, counts.of(Driver.STATUS_ON_LEAVE),
                        share(counts.of(Driver.STATUS_ON_LEAVE), total), AccentColor.INFO, LucideIcon.CLOCK,
                        Alert.Variant.INFO),
                tile(Driver.STATUS_SUSPENDED, counts.of(Driver.STATUS_SUSPENDED),
                        share(counts.of(Driver.STATUS_SUSPENDED), total), AccentColor.WARNING, LucideIcon.BAN,
                        Alert.Variant.WARNING)).build();
    }

    private static String share(long part, long total) {
        return (total == 0 ? 0 : Math.round(100.0 * part / total)) + "% of drivers";
    }

    private static Component tile(String label, long value, String detail, AccentColor accent, LucideIcon icon,
            Alert.Variant variant) {
        return Components.highlight(label, UIUtils.formatUnits((int) value))
                .valueFontSize(Font.Size.XXLARGE)
                .valueFirst()
                .accentColor(accent)
                .details(new Span(detail))
                .suffix(IconBadge.builder(icon.create(), variant).build())
                .ariaLabel(label + " drivers")
                .build();
    }
}
