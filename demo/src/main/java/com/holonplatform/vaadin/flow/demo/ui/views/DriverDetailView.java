package com.holonplatform.vaadin.flow.demo.ui.views;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Driver;
import com.holonplatform.vaadin.flow.demo.data.service.DriverService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.TimelineStepper;
import com.iyensoft.vaadin.flow.components.TimelineStepper.AuditEntry;
import com.iyensoft.vaadin.flow.components.TimelineStepper.Severity;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Driver detail: Overview, Licence, Employment and Activity tabs; Edit opens the form sheet. */
@PageTitle("Driver")
@Route(value = "drivers-detail", layout = DemoMainLayout.class)
public final class DriverDetailView extends EntityDetailView<Driver> {

    private final DriverService service;

    public DriverDetailView(DriverService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Driver> define() {
        return Components.entityDetail(new DriverListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Drivers")
                .masterRowContent(d -> new MasterRow(d.getName(), d.getLicenceNumber(), null, null, d.getStatus(),
                        DriverListView.STATUS_TONES.get(d.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("Operations", IndexView.class),
                        new BreadcrumbsItem("Drivers", DriverListView.class))
                .header(d -> Components.materialHeader()
                        .media(Components.avatar(d.getName()).build())
                        .headline(d.getName())
                        .subtitle(new Span(d.getLicenceNumber() + " · class " + d.getLicenceClass()))
                        .tags(Components.statusBadge(d.getStatus(), DriverListView.STATUS_TONES.get(d.getStatus())))
                        .build())
                .heroStrip(DriverDetailView::hero)
                .panel("Driver", d -> Components.keyValueList().asFields()
                        .addItem("Name", display(d.getName()))
                        .addItem("Status", display(d.getStatus())))
                .panel("Contact", d -> Components.keyValueList().asFields()
                        .addItem("Phone", display(d.getPhone()))
                        .addItem("Email", display(d.getEmail())))
                .overviewTabLabel("Overview")
                .tab("Licence", DriverDetailView::licence)
                .tab("Employment", DriverDetailView::employment)
                .tab("Activity", DriverDetailView::activity)
                .editFormDefinition(new DriverFormView(service).defineShared());
    }

    private static HeroStrip hero(Driver d) {
        return Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                .cells(List.of(
                        new HeroStrip.Cell("Status", d.getStatus(), null, false, HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Class", d.getLicenceClass(), null, false, HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Expires", UIUtils.formatDate(d.getLicenceExpiry()), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Hired", UIUtils.formatDate(d.getHireDate()), null, false,
                                HeroStrip.ValueVariant.DEFAULT)))
                .build();
    }

    private static KeyValueList licence(Driver d) {
        return Components.keyValueList().asFields()
                .addItem("Licence number", display(d.getLicenceNumber()))
                .addItem("Licence class", display(d.getLicenceClass()))
                .addItem("Licence expires", UIUtils.formatDate(d.getLicenceExpiry()));
    }

    private static KeyValueList employment(Driver d) {
        return Components.keyValueList().asFields()
                .addItem("Hired", UIUtils.formatDate(d.getHireDate()))
                .addItem("Notes", display(d.getNotes()));
    }

    private record Dated(String date, AuditEntry entry) {
    }

    private static TimelineStepper activity(Driver d) {
        LocalDate today = LocalDate.now();
        List<Dated> dated = new ArrayList<>();

        Severity statusSeverity = switch (d.getStatus() == null ? "" : d.getStatus()) {
            case Driver.STATUS_SUSPENDED -> Severity.ERROR;
            case Driver.STATUS_ON_LEAVE -> Severity.WARNING;
            default -> Severity.SUCCESS;
        };
        AuditEntry status = new AuditEntry("status", today.toString(), "System", "Status: " + d.getStatus())
                .severity(statusSeverity);
        if (d.getNotes() != null && !d.getNotes().isBlank()) {
            status.detail(d.getNotes());
        }
        dated.add(new Dated(today.toString(), status));

        LocalDate expiry = d.getLicenceExpiry();
        if (expiry != null) {
            boolean past = expiry.isBefore(today);
            Severity severity = past ? Severity.ERROR
                    : expiry.isBefore(today.plusDays(90)) ? Severity.WARNING : Severity.INFO;
            dated.add(new Dated(expiry.toString(),
                    new AuditEntry("expiry", expiry.toString(), "Licence", past ? "Licence expired" : "Licence expires")
                            .detail("Class " + d.getLicenceClass()).severity(severity)));
        }
        if (d.getHireDate() != null) {
            dated.add(new Dated(d.getHireDate().toString(), new AuditEntry("hired", d.getHireDate().toString(), "HR",
                    "Hired").severity(Severity.SUCCESS)));
        }
        dated.sort(Comparator.comparing(Dated::date).reversed());
        List<AuditEntry> entries = dated.stream().map(Dated::entry).toList();
        return TimelineStepper.builder().items(entries).hasMore(false).width("100%").build();
    }

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }
}
