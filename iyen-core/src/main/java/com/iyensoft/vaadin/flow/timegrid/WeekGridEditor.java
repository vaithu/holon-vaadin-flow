package com.iyensoft.vaadin.flow.timegrid;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.data.value.ValueChangeMode;

/**
 * Hours entered per row and per day of one week: a row for each project, task or cost centre, a column for each day.
 * The grid knows nothing about timesheets; the rows are whatever the application declares with {@link Row}.
 *
 * <p>One structure serves every screen size. On a desktop all seven days are columns. On a phone the stylesheet
 * ({@code week-grid.css}) shows a day strip and the cells of the selected day only, so a phone user enters one day at
 * a time.
 *
 * <pre>{@code
 * WeekGridEditor grid = WeekGridEditor.create(LocalDate.of(2026, 12, 7))
 *     .rows(List.of(new WeekGridEditor.Row("P1", "Apollo", "Design")))
 *     .available(allProjects)
 *     .onChange(g -> save(g.hours()));
 * }</pre>
 */
@StyleSheet("context://week-grid.css")
public class WeekGridEditor extends Composite<Div> implements HasSize {

    /** Days shown in a week. */
    public static final int DAYS = 7;

    /** Most hours that can be entered for one day. */
    public static final BigDecimal MAX_DAY_HOURS = BigDecimal.valueOf(24);

    /**
     * One line of the grid.
     *
     * @param key    stable identity of the line (a project or task id)
     * @param label  what the line is called
     * @param detail secondary text, may be null
     */
    public record Row(String key, String label, String detail) {
        public Row {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(label, "label");
        }
    }

    private final Map<String, Row> rows = new LinkedHashMap<>();
    private final Map<String, BigDecimal[]> hours = new LinkedHashMap<>();
    private final Map<String, Row> available = new LinkedHashMap<>();
    private final List<Consumer<WeekGridEditor>> listeners = new ArrayList<>();
    private final List<Span> dayTotals = new ArrayList<>();
    private final List<Span> stripTotals = new ArrayList<>();
    private final List<NativeButton> dayButtons = new ArrayList<>();
    private final Map<String, Span> rowTotals = new LinkedHashMap<>();
    private final Span grandTotal = new Span();
    private LocalDate weekStart;
    private boolean readOnly;
    private int selectedDay;

    private WeekGridEditor(LocalDate weekStart) {
        this.weekStart = Objects.requireNonNull(weekStart, "weekStart");
        this.selectedDay = defaultDay();
        render();
    }

    /**
     * @param weekStart the first day of the week shown
     * @return a new, empty grid
     */
    public static WeekGridEditor create(LocalDate weekStart) {
        return new WeekGridEditor(weekStart);
    }

    // ── Configuration ───────────────────────────────────────────────────────

    /**
     * Replaces the lines of the grid, keeping the hours of lines that stay.
     *
     * @param lines the lines, in order
     * @return this
     */
    public WeekGridEditor rows(Collection<Row> lines) {
        rows.clear();
        lines.forEach(r -> rows.put(r.key(), r));
        hours.keySet().retainAll(rows.keySet());
        rows.keySet().forEach(k -> hours.computeIfAbsent(k, x -> emptyWeek()));
        render();
        return this;
    }

    /**
     * Lines the user may add to the grid (those already in it are not offered). Without any, no "add" control is shown.
     *
     * @param lines the lines that can be added
     * @return this
     */
    public WeekGridEditor available(Collection<Row> lines) {
        available.clear();
        lines.forEach(r -> available.put(r.key(), r));
        render();
        return this;
    }

    /**
     * Sets the entered hours, one entry per line key, each with seven values starting at the week's first day.
     *
     * @param values hours by line key; a key that is not in the grid is added when {@link #available} knows it
     * @return this
     */
    public WeekGridEditor hours(Map<String, BigDecimal[]> values) {
        values.forEach((key, week) -> {
            Row row = rows.containsKey(key) ? rows.get(key) : available.get(key);
            if (row != null) {
                rows.put(key, row);
                hours.put(key, Arrays.copyOf(week, DAYS));
            }
        });
        render();
        return this;
    }

    /**
     * Moves the grid to another week; the hours stay with their weekday.
     *
     * @param start the first day of the week
     * @return this
     */
    public WeekGridEditor weekStart(LocalDate start) {
        this.weekStart = Objects.requireNonNull(start, "start");
        this.selectedDay = defaultDay();
        render();
        return this;
    }

    /**
     * Shows the hours without inputs, for a detail screen.
     *
     * @return this
     */
    public WeekGridEditor readOnly() {
        this.readOnly = true;
        render();
        return this;
    }

    /**
     * @param listener called after every change of an hour or of the lines
     * @return this
     */
    public WeekGridEditor onChange(Consumer<WeekGridEditor> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
        return this;
    }

    // ── Values ──────────────────────────────────────────────────────────────

    /**
     * @return a copy of the entered hours by line key, seven values each
     */
    public Map<String, BigDecimal[]> hours() {
        Map<String, BigDecimal[]> copy = new LinkedHashMap<>();
        hours.forEach((k, v) -> copy.put(k, v.clone()));
        return copy;
    }

    /**
     * @return the lines in the grid
     */
    public List<Row> rows() {
        return List.copyOf(rows.values());
    }

    /**
     * @return the first day of the week
     */
    public LocalDate weekStart() {
        return weekStart;
    }

    /**
     * @return all hours of the week
     */
    public BigDecimal total() {
        BigDecimal sum = BigDecimal.ZERO;
        for (int d = 0; d < DAYS; d++) {
            sum = sum.add(dayTotal(d));
        }
        return sum;
    }

    /**
     * @param day the index of the day, 0 for the first day of the week
     * @return the hours of that day over all lines
     */
    public BigDecimal dayTotal(int day) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal[] week : hours.values()) {
            sum = sum.add(week[day] == null ? BigDecimal.ZERO : week[day]);
        }
        return sum;
    }

    /**
     * @return what stops the grid from being saved, empty when it is valid
     */
    public List<String> validate() {
        List<String> problems = new ArrayList<>();
        for (int d = 0; d < DAYS; d++) {
            if (dayTotal(d).compareTo(MAX_DAY_HOURS) > 0) {
                problems.add(LocalizationProvider.localize("More than 24 hours on {0} {1}", "week_grid.over_limit",
                        dateLabel(d)));
            }
        }
        return problems;
    }

    // ── Rendering ───────────────────────────────────────────────────────────

    private void render() {
        Div root = getContent();
        root.removeAll();
        dayTotals.clear();
        stripTotals.clear();
        dayButtons.clear();
        rowTotals.clear();
        root.addClassName(CssClasses.CLASS_WEEK_GRID);
        root.setClassName(CssClasses.CLASS_WEEK_GRID_READONLY, readOnly);
        root.getElement().setAttribute("data-day", String.valueOf(selectedDay));

        root.add(dayStrip(), header());
        rows.values().forEach(r -> root.add(row(r)));
        if (rows.isEmpty()) {
            Span empty = new Span(LocalizationProvider.localize("No rows yet", "week_grid.empty"));
            empty.addClassName(CssClasses.CLASS_WG_EMPTY);
            root.add(empty);
        }
        root.add(footer());
        if (!readOnly && !availableToAdd().isEmpty()) {
            root.add(adder());
        }
        refreshTotals();
    }

    private Div dayStrip() {
        Div strip = new Div();
        strip.addClassName(CssClasses.CLASS_WG_DAYS);
        strip.getElement().setAttribute("role", "group");
        strip.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Select a day", "week_grid.day_group_aria"));
        for (int d = 0; d < DAYS; d++) {
            int index = d;
            NativeButton button = new NativeButton();
            button.addClassName(CssClasses.CLASS_WG_DAY);
            button.setClassName(CssClasses.CLASS_WG_DAY_SELECTED, d == selectedDay);
            button.getElement().setAttribute("aria-pressed", Boolean.toString(d == selectedDay));
            button.setAriaLabel(LocalizationProvider.localize("Select {0}", "week_grid.day_aria", dateLabel(d)));
            Span name = new Span(dayLabel(d, TextStyle.SHORT));
            name.addClassName(CssClasses.CLASS_WG_DAY_NAME);
            Span number = new Span(String.valueOf(day(d).getDayOfMonth()));
            number.addClassName(CssClasses.CLASS_WG_DAY_NUMBER);
            Span total = new Span();
            total.addClassName(CssClasses.CLASS_WG_DAY_TOTAL);
            stripTotals.add(total);
            button.add(name, number, total);
            button.addClickListener(e -> selectDay(index));
            dayButtons.add(button);
            strip.add(button);
        }
        return strip;
    }

    private Div header() {
        Div head = new Div();
        head.addClassNames(CssClasses.CLASS_WG_LINE, CssClasses.CLASS_WG_HEAD);
        Span label = new Span(LocalizationProvider.localize("Project", "week_grid.project"));
        label.addClassName(CssClasses.CLASS_WG_LABEL);
        head.add(label);
        for (int d = 0; d < DAYS; d++) {
            Span cell = new Span(dayLabel(d, TextStyle.SHORT) + " " + day(d).getDayOfMonth());
            cell.addClassName(CssClasses.CLASS_WG_CELL);
            cell.setClassName(CssClasses.CLASS_WG_WEEKEND, isWeekend(d));
            cell.getElement().setAttribute("data-i", String.valueOf(d));
            head.add(cell);
        }
        Span total = new Span(LocalizationProvider.localize("Total", "week_grid.total"));
        total.addClassName(CssClasses.CLASS_WG_TOTAL);
        head.add(total);
        return head;
    }

    private Div row(Row row) {
        Div line = new Div();
        line.addClassName(CssClasses.CLASS_WG_LINE);
        Div label = new Div();
        label.addClassName(CssClasses.CLASS_WG_LABEL);
        Span title = new Span(row.label());
        title.addClassName(CssClasses.CLASS_WG_LABEL_TITLE);
        label.add(title);
        if (row.detail() != null && !row.detail().isBlank()) {
            Span detail = new Span(row.detail());
            detail.addClassName(CssClasses.CLASS_WG_LABEL_DETAIL);
            label.add(detail);
        }
        line.add(label);
        BigDecimal[] week = hours.computeIfAbsent(row.key(), k -> emptyWeek());
        for (int d = 0; d < DAYS; d++) {
            line.add(cell(row, week, d));
        }
        Span total = new Span();
        total.addClassName(CssClasses.CLASS_WG_TOTAL);
        rowTotals.put(row.key(), total);
        line.add(total);
        if (!readOnly) {
            Button remove = new Button(LucideIcon.X.create());
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            remove.addClassName(CssClasses.CLASS_WG_REMOVE);
            remove.setAriaLabel(LocalizationProvider.localize("Remove {0}", "week_grid.remove_row_aria",
                    row.label()));
            remove.addClickListener(e -> {
                rows.remove(row.key());
                hours.remove(row.key());
                render();
                fire();
            });
            line.add(remove);
        }
        return line;
    }

    private Div cell(Row row, BigDecimal[] week, int day) {
        Div cell = new Div();
        cell.addClassName(CssClasses.CLASS_WG_CELL);
        cell.setClassName(CssClasses.CLASS_WG_WEEKEND, isWeekend(day));
        cell.getElement().setAttribute("data-i", String.valueOf(day));
        if (readOnly) {
            cell.setClassName(CssClasses.CLASS_WG_ZERO, week[day] == null || week[day].signum() == 0);
            cell.add(new Span(hoursText(week[day])));
            return cell;
        }
        NumberField field = new NumberField();
        field.setMin(0);
        field.setMax(MAX_DAY_HOURS.doubleValue());
        field.setStep(0.25);
        field.setPlaceholder("0");
        field.addClassName(CssClasses.CLASS_WG_INPUT);
        field.setAriaLabel(LocalizationProvider.localize("{0}, {1}", "week_grid.hours_aria",
                row.label(), dateLabel(day)));
        field.getElement().setAttribute("inputmode", "decimal");
        if (week[day] != null && week[day].signum() != 0) {
            field.setValue(week[day].doubleValue());
        }
        field.setValueChangeMode(ValueChangeMode.ON_CHANGE);
        field.addValueChangeListener(e -> {
            Double value = e.getValue();
            week[day] = value == null || value < 0 ? null : BigDecimal.valueOf(value);
            refreshTotals();
            fire();
        });
        cell.add(field);
        return cell;
    }

    private Div footer() {
        Div foot = new Div();
        foot.addClassNames(CssClasses.CLASS_WG_LINE, CssClasses.CLASS_WG_FOOT);
        Span label = new Span(LocalizationProvider.localize("Total", "week_grid.total"));
        label.addClassName(CssClasses.CLASS_WG_LABEL);
        foot.add(label);
        for (int d = 0; d < DAYS; d++) {
            Span cell = new Span();
            cell.addClassName(CssClasses.CLASS_WG_CELL);
            cell.setClassName(CssClasses.CLASS_WG_WEEKEND, isWeekend(d));
            cell.getElement().setAttribute("data-i", String.valueOf(d));
            dayTotals.add(cell);
            foot.add(cell);
        }
        grandTotal.addClassName(CssClasses.CLASS_WG_TOTAL);
        foot.add(grandTotal);
        return foot;
    }

    private Div adder() {
        Div box = new Div();
        box.addClassName(CssClasses.CLASS_WG_ADD);
        ComboBox<Row> picker = new ComboBox<>();
        picker.setLabel(LocalizationProvider.localize("Add a project", "week_grid.add_project_label"));
        picker.setPlaceholder(LocalizationProvider.localize("Choose a project", "week_grid.add_project_placeholder"));
        picker.setItems(availableToAdd());
        picker.setItemLabelGenerator(Row::label);
        picker.setClearButtonVisible(false);
        picker.addValueChangeListener(e -> {
            Row chosen = e.getValue();
            if (chosen != null) {
                rows.put(chosen.key(), chosen);
                hours.putIfAbsent(chosen.key(), emptyWeek());
                render();
                fire();
            }
        });
        box.add(picker);
        return box;
    }

    private List<Row> availableToAdd() {
        return available.values().stream().filter(r -> !rows.containsKey(r.key())).toList();
    }

    private void selectDay(int day) {
        selectedDay = day;
        getContent().getElement().setAttribute("data-day", String.valueOf(day));
        for (int i = 0; i < dayButtons.size(); i++) {
            dayButtons.get(i).setClassName(CssClasses.CLASS_WG_DAY_SELECTED, i == day);
            dayButtons.get(i).getElement().setAttribute("aria-pressed", Boolean.toString(i == day));
        }
    }

    private void refreshTotals() {
        for (int d = 0; d < dayTotals.size(); d++) {
            BigDecimal total = dayTotal(d);
            dayTotals.get(d).setText(hoursText(total));
            dayTotals.get(d).setClassName(CssClasses.CLASS_WG_OVER, total.compareTo(MAX_DAY_HOURS) > 0);
            stripTotals.get(d).setText(hoursText(total));
        }
        rowTotals.forEach((key, span) -> span.setText(hoursText(sum(hours.get(key)))));
        grandTotal.setText(hoursText(total()));
    }

    private void fire() {
        new ArrayList<>(listeners).forEach(l -> l.accept(this));
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private static BigDecimal[] emptyWeek() {
        return new BigDecimal[DAYS];
    }

    private static BigDecimal sum(BigDecimal[] week) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal h : week) {
            sum = sum.add(h == null ? BigDecimal.ZERO : h);
        }
        return sum;
    }

    private static String hoursText(BigDecimal value) {
        return value == null || value.signum() == 0 ? "–" : UIUtils.formatDecimal(value);
    }

    private boolean isWeekend(int index) {
        DayOfWeek dow = day(index).getDayOfWeek();
        return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
    }

    private LocalDate day(int index) {
        return weekStart.plusDays(index);
    }

    private String dayLabel(int index, TextStyle style) {
        DayOfWeek dow = day(index).getDayOfWeek();
        UI ui = UI.getCurrent();
        return dow.getDisplayName(style, ui != null ? ui.getLocale() : Locale.getDefault());
    }

    private String dateLabel(int index) {
        UI ui = UI.getCurrent();
        Locale locale = ui != null ? ui.getLocale() : Locale.getDefault();
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(day(index));
    }

    private int defaultDay() {
        long offset = ChronoUnit.DAYS.between(weekStart, LocalDate.now());
        return offset >= 0 && offset < DAYS ? (int) offset : 0;
    }
}
