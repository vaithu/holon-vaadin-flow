package com.holonplatform.vaadin.flow.demo.ui.views;

import com.iyensoft.vaadin.flow.components.builders.PhoneDetailPresentation;

import java.math.BigDecimal;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;
import com.holonplatform.vaadin.flow.demo.data.service.TimesheetService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.iyensoft.vaadin.flow.timegrid.WeekGridEditor;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Timesheet detail: the hours grid in read-only form, and approve or reject for a submitted week. */
@PageTitle("Timesheet")
@Route(value = "timesheet-detail", layout = DemoMainLayout.class)
public final class TimesheetDetailView extends EntityDetailView<Timesheet> {

    private static final String APPROVER = "Maria Schmidt";

    private final TimesheetService service;

    public TimesheetDetailView(TimesheetService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Timesheet> define() {
        return Components.entityDetail(new TimesheetsListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Timesheets")
                .masterRowContent(t -> new MasterRow(t.getEmployeeName(),
                        t.getNumber() + " · " + TimesheetsListView.week(t), TimesheetsListView.hours(t),
                        TimesheetsListView.STATUS_TONES.get(t.getStatus()), t.getStatus(),
                        TimesheetsListView.STATUS_TONES.get(t.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("Time", IndexView.class),
                        new BreadcrumbsItem("Timesheets", TimesheetsListView.class))
                .header(t -> Components.materialHeader()
                        .media(Components.avatar(t.getEmployeeName()).build())
                        .headline(t.getEmployeeName())
                        .subtitle(new Span(t.getNumber() + " · " + TimesheetsListView.week(t)))
                        .tags(Components.statusBadge(t.getStatus(),
                                badge(TimesheetsListView.STATUS_TONES.get(t.getStatus()))))
                        .build())
                .heroStrip(t -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Total", TimesheetsListView.hours(t), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Overtime", overtime(t), null, false,
                                        t.getTotalHours().compareTo(BigDecimal.valueOf(40)) > 0
                                                ? HeroStrip.ValueVariant.ALERT : HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Approver", t.getApprover() == null ? "—" : t.getApprover(), null,
                                        false, HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Hours", t -> hoursGrid(service, t))
                .panel("Notes", t -> Components.keyValueList().asFields()
                        .addItem("Note", t.getNotes() == null ? "—" : t.getNotes()))
                .on(PhoneDetailPresentation.<Timesheet>builder()
                    .tile(VaadinIcon.CHECK, "Approve", t -> decide(service, t, Timesheet.STATUS_APPROVED))
                    .tile(VaadinIcon.CLOSE, "Reject", t -> decide(service, t, Timesheet.STATUS_REJECTED))
                .build())

                .action("Reject", VaadinIcon.CLOSE, t -> decide(service, t, Timesheet.STATUS_REJECTED))
                .action(ActionType.PRIMARY, "Approve", VaadinIcon.CHECK,
                        t -> decide(service, t, Timesheet.STATUS_APPROVED));
    }

    private static Component hoursGrid(TimesheetService service, Timesheet t) {
        List<WeekGridEditor.Row> rows = service.hours(t.getNumber()).keySet().stream()
                .map(k -> new WeekGridEditor.Row(k, k, TimesheetService.PROJECTS.getOrDefault(k, ""))).toList();
        return WeekGridEditor.create(t.getWeekStart()).rows(rows).hours(service.hours(t.getNumber())).readOnly();
    }

    private static String overtime(Timesheet t) {
        BigDecimal over = t.getTotalHours().subtract(BigDecimal.valueOf(40));
        return over.signum() > 0 ? UIUtils.formatDecimal(over) + " h" : "—";
    }

    private static StatusBadge.Variant badge(AccentColor tone) {
        if (tone == null) {
            return StatusBadge.Variant.DEFAULT;
        }
        return switch (tone) {
            case SUCCESS -> StatusBadge.Variant.SUCCESS;
            case WARNING -> StatusBadge.Variant.WARNING;
            case ERROR -> StatusBadge.Variant.DANGER;
            case INFO -> StatusBadge.Variant.INFO;
            default -> StatusBadge.Variant.DEFAULT;
        };
    }

    private static void decide(TimesheetService service, Timesheet t, String to) {
        if (service.transition(t, Timesheet.STATUS_SUBMITTED, to, APPROVER)) {
            Notification.show("Timesheet " + t.getNumber() + " " + to.toLowerCase());
            UI.getCurrent().getPage().reload();
        } else {
            Notification.show("Only a submitted timesheet can be approved or rejected");
        }
    }
}
