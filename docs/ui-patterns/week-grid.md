# Week grid (timesheet hours)

Use `WeekGridEditor` when a user enters hours per row (project, task) for each day of one week. One DOM serves both
sizes: seven day columns on desktop, a day strip with the selected day's cell on a phone.

## In a form

```java
.formStep("Hours", "Hours per project and day",
        s -> s.weekGrid(() -> WeekGridEditor.create(LocalDate.now())
                        .available(projects),           // Rows offered by "Add a project"
                Timesheet::getWeekStart,                 // the grid follows the week field
                (t, grid) -> t.setHours(grid.hours())))  // Map<key, BigDecimal[7]>
```

The step blocks saving when a day exceeds 24 hours (`validate()`).

## In a detail

```java
.detailPanel("Hours", t -> WeekGridEditor.create(t.getWeekStart()).rows(rows).hours(hours).readOnly())
```

Working example: `TimesheetsListView`, `TimesheetsNewView`, `TimesheetDetailView` in the demo. Styling is in
`week-grid.css`; it uses the `--native-*` tokens only.
