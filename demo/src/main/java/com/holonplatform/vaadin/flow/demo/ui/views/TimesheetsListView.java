package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;
import com.holonplatform.vaadin.flow.demo.data.service.TimesheetService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Timesheets list: one row per employee week, declared with the framework's list builder. */
@PageTitle("Timesheets")
@Route(value = "timesheets", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class TimesheetsListView extends EntityListView<Timesheet> {

    static final Map<String, AccentColor> STATUS_TONES = Map.of(Timesheet.STATUS_APPROVED, AccentColor.SUCCESS,
            Timesheet.STATUS_SUBMITTED, AccentColor.INFO, Timesheet.STATUS_REJECTED, AccentColor.ERROR);

    public TimesheetsListView(TimesheetService service) {
        super(definition(service));
    }

    static EntityListBuilder<Timesheet> definition(TimesheetService service) {
        return Components.entityList(Timesheet.class, service)
                .route(TimesheetsListView.class)
                .detail(TimesheetDetailView.class)
                .title("Timesheets")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Time", IndexView.class), new BreadcrumbsItem("Timesheets"))
                        .headline("Timesheets", new Span(total + " total"))
                        .subtitle(new Span(count(service, Timesheet.STATUS_SUBMITTED) + " awaiting approval"))
                        .build())
                .filter("All", null)
                .filter("Draft", TimesheetService.STATUS.eq(Timesheet.STATUS_DRAFT))
                .filter("Submitted", TimesheetService.STATUS.eq(Timesheet.STATUS_SUBMITTED))
                .filter("Approved", TimesheetService.STATUS.eq(Timesheet.STATUS_APPROVED))
                .filter("Rejected", TimesheetService.STATUS.eq(Timesheet.STATUS_REJECTED))
                .stats(() -> stats(service))
                .columns("number", "employeeName", "weekStart", "status", "approver", "totalHours")
                .columnHeader("number", "Timesheet")
                .columnHeader("employeeName", "Employee")
                .columnHeader("weekStart", "Week")
                .columnHeader("approver", "Approver")
                .columnHeader("totalHours", "Hours")
                .searchPrompt("Search by employee or number…")
                .columnStyler(TimesheetsListView::styleColumns)
                .phoneSearchPrompt("Search timesheets")
                .phoneRow(t -> new PhoneRow(UIUtils.initials(t.getEmployeeName()), t.getEmployeeName(),
                        t.getNumber() + " · " + week(t), hours(t), tone(t)))
                .masterRow(t -> new MasterRow(t.getEmployeeName(), t.getNumber() + " · " + week(t), hours(t),
                        tone(t), t.getStatus(), STATUS_TONES.get(t.getStatus())))
                .bulkAction(VaadinIcon.CHECK, "Approve", Timesheet::awaitsApproval,
                        rows -> rows.forEach(t -> service.transition(t, Timesheet.STATUS_SUBMITTED,
                                Timesheet.STATUS_APPROVED, "Maria Schmidt")))
                .destructiveBulkAction(VaadinIcon.CLOSE, "Reject", Timesheet::awaitsApproval,
                        rows -> rows.forEach(t -> service.transition(t, Timesheet.STATUS_SUBMITTED,
                                Timesheet.STATUS_REJECTED, "Maria Schmidt")))
                .idOf(Timesheet::getId)
                .create("New timesheet", TimesheetsNewView.class);
    }

    static String week(Timesheet t) {
        return UIUtils.formatDateShort(t.getWeekStart()) + " – " + UIUtils.formatDateShort(t.weekEnd());
    }

    static String hours(Timesheet t) {
        return UIUtils.formatDecimal(t.getTotalHours()) + " h";
    }

    private static AccentColor tone(Timesheet t) {
        return STATUS_TONES.get(t.getStatus());
    }

    private static long count(TimesheetService service, String status) {
        return service.count("TimesheetService.STATUS.eq(" + status + ")", TimesheetService.STATUS.eq(status));
    }

    private static Component stats(TimesheetService service) {
        return Responsive.statRow(
                tile("Awaiting approval", String.valueOf(count(service, Timesheet.STATUS_SUBMITTED)), "submitted", AccentColor.INFO),
                tile("Approved", String.valueOf(count(service, Timesheet.STATUS_APPROVED)), "ready for payroll", AccentColor.GREEN),
                tile("Rejected", String.valueOf(count(service, Timesheet.STATUS_REJECTED)), "need a correction", AccentColor.ERROR),
                tile("Drafts", String.valueOf(count(service, Timesheet.STATUS_DRAFT)), "not submitted", AccentColor.WARNING)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        return Components.highlight(label, value).details(new Span(detail)).accentColor(accent).build();
    }

    private static void styleColumns(List<? extends Grid.Column<Timesheet>> columns) {
        columns.forEach(c -> c.setWidth("120px").setFlexGrow(1));
        col(columns, "number").ifPresent(c -> c.setWidth("130px").setFlexGrow(0));
        col(columns, "employeeName").ifPresent(c -> c.setWidth("200px").setFlexGrow(2));
        col(columns, "weekStart").ifPresent(c -> c.setRenderer(LitRenderer.<Timesheet>of(
                "<span class=\"crm-muted\">${item.w}</span>").withProperty("w", TimesheetsListView::week)));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(
                LitRenderer.<Timesheet>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                        .withProperty("c", t -> pillSuffix(tone(t)))
                        .withProperty("l", Timesheet::getStatus)));
        col(columns, "totalHours").ifPresent(c -> c.setWidth("100px").setTextAlign(ColumnTextAlign.END).setRenderer(
                LitRenderer.<Timesheet>of("<span class=\"crm-num\">${item.v}</span>")
                        .withProperty("v", TimesheetsListView::hours)));
    }

    private static String pillSuffix(AccentColor tone) {
        return tone == null ? "neutral" : tone.name().toLowerCase();
    }

    private static Optional<? extends Grid.Column<Timesheet>> col(List<? extends Grid.Column<Timesheet>> columns,
            String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }
}
