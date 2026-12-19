package com.holonplatform.vaadin.flow.demo.ui.views;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import com.holonplatform.vaadin.flow.demo.data.entity.Timesheet;
import com.holonplatform.vaadin.flow.demo.data.service.TimesheetService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityFormBuilder;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.iyensoft.vaadin.flow.timegrid.WeekGridEditor;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** "New timesheet": the week and the hours grid are declared here, the screen is the framework's. */
@PageTitle("New timesheet")
@Route(value = "timesheets-new", layout = DemoMainLayout.class)
public final class TimesheetsNewView extends EntityFormView<Timesheet> {

    private final TimesheetService service;

    public TimesheetsNewView(TimesheetService service) {
        this.service = service;
    }

    @Override
    protected EntityFormBuilder<Timesheet> define() {
        return Components.entityForm(Timesheet.class, Timesheet::new)
                .entityLabel("timesheet")
                .returnToList("Timesheets", TimesheetsListView.class)
                .stepProgressLabel("Timesheet")
                .initialValues(t -> {
                    t.setStatus(Timesheet.STATUS_DRAFT);
                    t.setEmployeeName("Elena Lindqvist");
                    t.setWeekStart(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
                })
                .formStep("Week", "Who is reporting and for which week",
                        s -> s.fields("employeeName", "weekStart"))
                .formStep("Hours", "Hours per project and day",
                        s -> s.weekGrid(() -> grid(), Timesheet::getWeekStart,
                                (t, g) -> t.setHours(g.hours())))
                .formStep("Notes", "Anything the approver should know", s -> s.fields("notes"))
                .saveEntity(t -> {
                    t.setNumber(service.nextNumber());
                    service.save(t);
                    return null;
                });
    }

    /** A grid offering every project. */
    static WeekGridEditor grid() {
        return WeekGridEditor.create(LocalDate.now())
                .available(TimesheetService.PROJECTS.entrySet().stream()
                        .map(e -> new WeekGridEditor.Row(e.getKey(), e.getKey(), e.getValue())).toList());
    }
}
