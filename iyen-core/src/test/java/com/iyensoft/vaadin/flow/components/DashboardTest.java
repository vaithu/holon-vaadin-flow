package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class DashboardTest {

    @BeforeEach
    void setUp() {
        UI.setCurrent(new UI());
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
    }

    // ---------------------------------------------------------------------
    // Layout
    // ---------------------------------------------------------------------

    @Test
    void dashboard_usesRowGridAndStyleClasses() {
        Dashboard dashboard = new Dashboard();

        assertThat(dashboard.getClassNames()).contains("dashboard");
        Component grid = dashboard.getChildren().findFirst().orElseThrow();
        assertThat(((Div) grid).getClassNames()).contains("row", "dashboard__grid");
    }

    @Test
    void widgetCell_hasResponsiveSpansForDefaultColumns() {
        DashboardWidget widget = new DashboardWidget("Revenue");
        widget.setColspan(2);
        Dashboard dashboard = new Dashboard(widget);

        Div cell = dashboard.getCell(widget).orElseThrow();
        assertThat(cell.getClassNames()).contains("dashboard__cell", "col-span-12", "md:col-span-12",
                "lg:col-span-8", "xl:col-span-6");
        assertThat(cell.getChildren()).containsExactly(widget);
    }

    @Test
    void widgetCell_followsCustomColumns() {
        DashboardWidget widget = new DashboardWidget("A");
        Dashboard dashboard = new Dashboard(widget);

        dashboard.setColumns(2);
        dashboard.setColumns(ViewMode.DESKTOP, 6);

        assertThat(dashboard.getColumns()).isEqualTo(2);
        assertThat(dashboard.getColumns(ViewMode.TABLET)).isEqualTo(2);
        assertThat(dashboard.getColumns(ViewMode.ULTRA_WIDE)).isEqualTo(6);
        assertThat(dashboard.getMaximumColumnCount()).isEqualTo(6);
        Div cell = dashboard.getCell(widget).orElseThrow();
        assertThat(cell.getClassNames()).contains("col-span-6", "lg:col-span-2")
                .doesNotContain("xl:col-span-3");
    }

    @Test
    void gridSpan_clampsColspanToColumns() {
        assertThat(Dashboard.gridSpan(1, 4)).isEqualTo(3);
        assertThat(Dashboard.gridSpan(3, 4)).isEqualTo(9);
        assertThat(Dashboard.gridSpan(5, 4)).isEqualTo(12);
        assertThat(Dashboard.gridSpan(2, 1)).isEqualTo(12);
    }

    @Test
    void rowspan_isAppliedAsGridRowTokenAndRefreshed() {
        DashboardWidget widget = new DashboardWidget("Tall");
        Dashboard dashboard = new Dashboard(widget);
        assertThat(dashboard.getCell(widget).orElseThrow().getStyle().get("grid-row")).isNull();
        assertThat(dashboard.getCell(widget).orElseThrow().getStyle().get("--dashboard-cell-row-span")).isNull();

        widget.setRowspan(2);

        assertThat(dashboard.getCell(widget).orElseThrow().getStyle().get("--dashboard-cell-row-span"))
                .isEqualTo("2");
    }

    @Test
    void invalidConfiguration_isRejected() {
        Dashboard dashboard = new Dashboard();
        assertThatIllegalArgumentException().isThrownBy(() -> dashboard.setColumns(5));
        assertThatIllegalArgumentException().isThrownBy(() -> dashboard.setColumns(ViewMode.MOBILE_PORTRAIT, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> new DashboardWidget().setColspan(0));
        assertThatIllegalArgumentException().isThrownBy(() -> new DashboardWidget().setRowspan(0));
        assertThatIllegalArgumentException().isThrownBy(() -> dashboard.add(new Span("x")));
        assertThatNullPointerException().isThrownBy(() -> dashboard.setColumns(null, 2));
    }

    @Test
    void cssVariablesAndDenseLayout_areApplied() {
        Dashboard dashboard = new Dashboard();
        dashboard.setGap("2rem");
        dashboard.setMinimumRowHeight("10rem");
        dashboard.setPadding("1rem");
        dashboard.setDenseLayout(true);

        assertThat(dashboard.getStyle().get("--dashboard-gap")).isEqualTo("2rem");
        assertThat(dashboard.getStyle().get("--dashboard-row-min-height")).isEqualTo("10rem");
        assertThat(dashboard.getStyle().get("--dashboard-padding")).isEqualTo("1rem");
        assertThat(dashboard.getGap()).isEqualTo("2rem");
        Div grid = (Div) dashboard.getChildren().findFirst().orElseThrow();
        assertThat(grid.getClassNames()).contains("grid-flow-dense");

        dashboard.setGap(null);
        assertThat(dashboard.getStyle().get("--dashboard-gap")).isNull();
    }

    // ---------------------------------------------------------------------
    // Widget
    // ---------------------------------------------------------------------

    @Test
    void widget_routesContentAndHeader() {
        Span body = new Span("body");
        Button action = new Button("…");
        DashboardWidget widget = new DashboardWidget("Sales");
        widget.add(body);
        widget.setHeaderContent(action);

        assertThat(widget.getHeaderTitle()).isEqualTo("Sales");
        assertThat(widget.getElement().getAttribute("role")).isEqualTo("region");
        assertThat(widget.getElement().getAttribute("aria-label")).isEqualTo("Sales");
        assertThat(widget.getContent().getChildren()).containsExactly(body);
        assertThat(widget.getHeaderContent().getChildren()).containsExactly(action);

        widget.removeAll();
        assertThat(widget.getContent().getChildren()).isEmpty();
        assertThat(widget.getHeaderContent().getChildren()).containsExactly(action);
    }

    // ---------------------------------------------------------------------
    // Sections
    // ---------------------------------------------------------------------

    @Test
    void section_rendersFullWidthWithOwnGrid() {
        DashboardWidget a = new DashboardWidget("A");
        DashboardWidget b = new DashboardWidget("B");
        Dashboard dashboard = new Dashboard();
        DashboardSection section = dashboard.addSection("Ops");
        section.add(a, b);

        assertThat(dashboard.getSections()).containsExactly(section);
        assertThat(dashboard.getWidgets()).containsExactly(a, b);
        assertThat(section.getWidgets()).containsExactly(a, b);
        assertThat(dashboard.getCell(section).orElseThrow().getClassNames())
                .contains("dashboard__cell--section", "col-span-12");
        assertThat(section.getGrid().getClassNames()).contains("row", "dashboard__grid");
        assertThat(dashboard.getCell(a).orElseThrow().getParent()).hasValue(section.getGrid());
    }

    @Test
    void section_acceptsOnlyWidgets() {
        DashboardSection section = new DashboardSection("S");
        assertThatIllegalArgumentException().isThrownBy(() -> section.add(new Span("x")));
        assertThatIllegalArgumentException().isThrownBy(() -> new Dashboard(section).moveItem(section, section, 0));
    }

    @Test
    void section_widgetsAddedBeforeAdoptionAreRendered() {
        DashboardWidget a = new DashboardWidget("A");
        DashboardSection section = new DashboardSection("S");
        section.add(a);

        Dashboard dashboard = new Dashboard(section);

        assertThat(dashboard.getCell(a)).isPresent();
        assertThat(dashboard.getWidgets()).containsExactly(a);
    }

    // ---------------------------------------------------------------------
    // Item management
    // ---------------------------------------------------------------------

    @Test
    void moveItem_reordersAndMovesBetweenContainers() {
        DashboardWidget a = new DashboardWidget("A");
        DashboardWidget b = new DashboardWidget("B");
        DashboardWidget c = new DashboardWidget("C");
        Dashboard dashboard = new Dashboard(a, b, c);
        Div grid = (Div) dashboard.getChildren().findFirst().orElseThrow();

        dashboard.moveItem(c, 0);
        assertThat(dashboard.getItems()).containsExactly(c, a, b);
        assertThat(grid.getChildren()).containsExactly(dashboard.getCell(c).orElseThrow(),
                dashboard.getCell(a).orElseThrow(), dashboard.getCell(b).orElseThrow());

        DashboardSection section = dashboard.addSection("S");
        dashboard.moveItem(a, section, 0);
        assertThat(dashboard.getItems()).containsExactly(c, b, section);
        assertThat(section.getWidgets()).containsExactly(a);
        assertThat(dashboard.getCell(a).orElseThrow().getParent()).hasValue(section.getGrid());
    }

    @Test
    void addingWidgetToAnotherDashboard_detachesFromPrevious() {
        DashboardWidget a = new DashboardWidget("A");
        Dashboard first = new Dashboard(a);
        Dashboard second = new Dashboard();

        second.add(a);

        assertThat(first.getItems()).isEmpty();
        assertThat(first.getCell(a)).isEmpty();
        assertThat(second.getItems()).containsExactly(a);
    }

    @Test
    void remove_andRemoveAll_clearItemsAndCells() {
        DashboardWidget a = new DashboardWidget("A");
        DashboardWidget b = new DashboardWidget("B");
        Dashboard dashboard = new Dashboard(a, b);

        dashboard.remove(a);
        assertThat(dashboard.getItems()).containsExactly(b);
        assertThat(dashboard.getCell(a)).isEmpty();

        dashboard.removeAll();
        assertThat(dashboard.getItems()).isEmpty();
        Div grid = (Div) dashboard.getChildren().findFirst().orElseThrow();
        assertThat(grid.getChildren()).isEmpty();
    }

    @Test
    void programmaticChanges_doNotFireEvents() {
        DashboardWidget a = new DashboardWidget("A");
        DashboardWidget b = new DashboardWidget("B");
        Dashboard dashboard = new Dashboard(a, b);
        AtomicBoolean fired = new AtomicBoolean();
        dashboard.addItemMovedListener(e -> fired.set(true));
        dashboard.addItemRemovedListener(e -> fired.set(true));

        dashboard.moveItem(b, 0);
        dashboard.remove(a);

        assertThat(fired).isFalse();
    }

    // ---------------------------------------------------------------------
    // Edit mode
    // ---------------------------------------------------------------------

    @Test
    void editable_addsToolbarAndDragSupport() {
        DashboardWidget a = new DashboardWidget("A");
        Dashboard dashboard = new Dashboard(a);
        assertThat(toolbarButton(dashboard, a, "Remove")).isNull();

        dashboard.setEditable(true);

        Div cell = dashboard.getCell(a).orElseThrow();
        assertThat(dashboard.getClassNames()).contains("dashboard--editable");
        assertThat(cell.getElement().getProperty("draggable")).isEqualTo("true");
        assertThat(cell.getChildren().map(Component::getElement)
                .filter(e -> "toolbar".equals(e.getAttribute("role"))).findFirst().orElseThrow()
                .getAttribute("aria-label")).isEqualTo("A");
        assertThat(toolbarButton(dashboard, a, "Remove")).isNotNull();
        assertThat(toolbarButton(dashboard, a, "Move backward").isEnabled()).isFalse();
        assertThat(toolbarButton(dashboard, a, "Move forward").isEnabled()).isFalse();
        assertThat(toolbarButton(dashboard, a, "Decrease width").isEnabled()).isFalse();

        dashboard.setEditable(false);
        assertThat(toolbarButton(dashboard, a, "Remove")).isNull();
    }

    @Test
    void toolbarMove_firesItemMovedEvent() {
        DashboardWidget a = new DashboardWidget("A");
        DashboardWidget b = new DashboardWidget("B");
        Dashboard dashboard = new Dashboard(a, b);
        dashboard.setEditable(true);
        List<Dashboard.ItemMovedEvent> events = new ArrayList<>();
        dashboard.addItemMovedListener(events::add);

        toolbarButton(dashboard, b, "Move backward").click();

        assertThat(dashboard.getItems()).containsExactly(b, a);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getItem()).isSameAs(b);
        assertThat(events.get(0).getIndex()).isZero();
        assertThat(events.get(0).getPreviousIndex()).isEqualTo(1);
        assertThat(events.get(0).getSection()).isEmpty();
        assertThat(toolbarButton(dashboard, b, "Move backward").isEnabled()).isFalse();
        assertThat(toolbarButton(dashboard, a, "Move forward").isEnabled()).isFalse();
    }

    @Test
    void toolbarResize_firesItemResizedEventAndUpdatesCell() {
        DashboardWidget a = new DashboardWidget("A");
        Dashboard dashboard = new Dashboard(a);
        dashboard.setEditable(true);
        List<Dashboard.ItemResizedEvent> events = new ArrayList<>();
        dashboard.addItemResizedListener(events::add);

        toolbarButton(dashboard, a, "Increase width").click();
        toolbarButton(dashboard, a, "Increase height").click();

        assertThat(a.getColspan()).isEqualTo(2);
        assertThat(a.getRowspan()).isEqualTo(2);
        assertThat(events).extracting(Dashboard.ItemResizedEvent::getColspan).containsExactly(2, 2);
        assertThat(events).extracting(Dashboard.ItemResizedEvent::getRowspan).containsExactly(1, 2);
        Div cell = dashboard.getCell(a).orElseThrow();
        assertThat(cell.getClassNames()).contains("xl:col-span-6");
        assertThat(cell.getStyle().get("--dashboard-cell-row-span")).isEqualTo("2");
        assertThat(toolbarButton(dashboard, a, "Decrease width").isEnabled()).isTrue();
    }

    @Test
    void toolbarResize_shrinksFullWidthWidgetFromTheRealColumnCount() {
        DashboardWidget a = new DashboardWidget("A");
        a.setSize(WidgetSize.FULL);
        Dashboard dashboard = new Dashboard(a);
        dashboard.setEditable(true);

        toolbarButton(dashboard, a, "Decrease width").click();

        assertThat(a.getColspan()).isEqualTo(dashboard.getMaximumColumnCount() - 1);
    }

    // ---------------------------------------------------------------------
    // Size presets
    // ---------------------------------------------------------------------

    @Test
    void sizePreset_setsSpansAndRefreshesCellOnce() {
        DashboardWidget widget = new DashboardWidget("Revenue");
        Dashboard dashboard = new Dashboard(widget);
        assertThat(widget.getSize()).contains(WidgetSize.SMALL);

        widget.setSize(WidgetSize.LARGE);

        assertThat(widget.getColspan()).isEqualTo(2);
        assertThat(widget.getRowspan()).isEqualTo(2);
        assertThat(widget.getSize()).contains(WidgetSize.LARGE);
        Div cell = dashboard.getCell(widget).orElseThrow();
        assertThat(cell.getClassNames()).contains("xl:col-span-6");
        assertThat(cell.getStyle().get("--dashboard-cell-row-span")).isEqualTo("2");
    }

    @Test
    void sizePreset_fullSpansTheWholeRowAtEveryBreakpoint() {
        DashboardWidget widget = Components.dashboardWidget().title("Hero").size(WidgetSize.FULL).build();
        Dashboard dashboard = new Dashboard(widget);

        assertThat(dashboard.getCell(widget).orElseThrow().getClassNames())
                .contains("col-span-12", "md:col-span-12", "lg:col-span-12", "xl:col-span-12");
    }

    @Test
    void sizePreset_customSpansHaveNoPreset() {
        DashboardWidget widget = new DashboardWidget("Custom");
        widget.setColspan(4);
        widget.setRowspan(3);

        assertThat(widget.getSize()).isEmpty();
        assertThat(WidgetSize.of(3, 1)).contains(WidgetSize.WIDE);
        assertThat(WidgetSize.of(1, 2)).contains(WidgetSize.TALL);
        assertThatNullPointerException().isThrownBy(() -> widget.setSize(null));
    }
    @Test
    void toolbarRemove_firesItemRemovedEvent() {
        DashboardWidget a = new DashboardWidget("A");
        Dashboard dashboard = new Dashboard();
        DashboardSection section = dashboard.addSection("S");
        section.add(a);
        dashboard.setEditable(true);
        List<Dashboard.ItemRemovedEvent> events = new ArrayList<>();
        dashboard.addItemRemovedListener(events::add);

        toolbarButton(dashboard, a, "Remove").click();

        assertThat(section.getWidgets()).isEmpty();
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getItem()).isSameAs(a);
        assertThat(events.get(0).getSection()).hasValue(section);
    }

    @Test
    void i18n_isUsedForToolbarLabels() {
        DashboardWidget a = new DashboardWidget("A");
        Dashboard dashboard = new Dashboard(a);
        dashboard.setI18n(new Dashboard.I18n().setRemove("Entfernen"));
        dashboard.setEditable(true);

        assertThat(toolbarButton(dashboard, a, "Entfernen")).isNotNull();
    }

    // ---------------------------------------------------------------------
    // Layout persistence
    // ---------------------------------------------------------------------

    /** Catalog built in code: a, b, c at the top level and section "team" with x, y. */
    private static Dashboard catalog(boolean editable) {
        Dashboard dashboard = new Dashboard(keyed("a"), keyed("b"), keyed("c"));
        DashboardSection team = dashboard.addSection("Team");
        team.setItemKey("team");
        team.add(keyed("x"), keyed("y"));
        dashboard.setEditable(editable);
        return dashboard;
    }

    private static DashboardWidget keyed(String key) {
        DashboardWidget widget = new DashboardWidget(key.toUpperCase());
        widget.setItemKey(key);
        return widget;
    }

    private static List<String> structure(Dashboard dashboard) {
        List<String> result = new ArrayList<>();
        for (Component item : dashboard.getItems()) {
            if (item instanceof DashboardSection section) {
                result.add(section.getItemKey().orElseThrow() + section.getWidgets().stream()
                        .map(w -> w.getItemKey().orElseThrow()).toList());
            } else {
                DashboardWidget widget = (DashboardWidget) item;
                result.add(widget.getItemKey().orElseThrow() + ":" + widget.getColspan() + "x" + widget.getRowspan());
            }
        }
        return result;
    }

    private static DashboardWidget widget(Dashboard dashboard, String key) {
        return dashboard.getWidgets().stream()
                .filter(w -> w.getItemKey().filter(key::equals).isPresent())
                .findFirst().orElseThrow();
    }

    @Test
    void getLayout_capturesOrderSectionsAndSpans() {
        Dashboard dashboard = catalog(false);
        widget(dashboard, "b").setColspan(2);
        widget(dashboard, "b").setRowspan(3);

        DashboardLayout layout = dashboard.getLayout();

        assertThat(layout.items()).extracting(DashboardLayout.Item::key).containsExactly("a", "b", "c", "team");
        assertThat(layout.find("b")).hasValueSatisfying(b -> {
            assertThat(b.colspan()).isEqualTo(2);
            assertThat(b.rowspan()).isEqualTo(3);
        });
        assertThat(layout.find("team").orElseThrow().widgets()).extracting(DashboardLayout.Item::key)
                .containsExactly("x", "y");
        assertThat(layout.removed()).isEmpty();
    }

    @Test
    void getLayout_requiresUniqueKeys() {
        Dashboard dashboard = new Dashboard(keyed("a"), new DashboardWidget("No key"));
        assertThatIllegalStateException().isThrownBy(dashboard::getLayout).withMessageContaining("No key");

        Dashboard duplicates = new Dashboard(keyed("a"), keyed("a"));
        assertThatIllegalStateException().isThrownBy(duplicates::getLayout).withMessageContaining("Duplicate");
        assertThatIllegalStateException().isThrownBy(() -> duplicates.setLayout(DashboardLayout.empty()));
    }

    @Test
    void userEdits_roundTripIntoFreshDashboard() {
        Dashboard edited = catalog(true);
        List<Object> events = new ArrayList<>();
        toolbarButton(edited, widget(edited, "c"), "Move backward").click();
        toolbarButton(edited, widget(edited, "a"), "Increase width").click();
        toolbarButton(edited, widget(edited, "b"), "Remove").click();
        edited.moveItem(widget(edited, "y"), null, 0);
        DashboardLayout saved = edited.getLayout();
        assertThat(saved.removed()).containsExactly("b");

        Dashboard restored = catalog(true);
        restored.addItemMovedListener(events::add);
        restored.addItemResizedListener(events::add);
        restored.addItemRemovedListener(events::add);
        restored.setLayout(saved);

        assertThat(structure(restored)).containsExactly("y:1x1", "a:2x1", "c:1x1", "team[x]");
        assertThat(structure(restored)).isEqualTo(structure(edited));
        assertThat(restored.getLayout()).isEqualTo(saved);
        assertThat(events).isEmpty();
        // Cells and toolbars are rendered for the new arrangement
        assertThat(restored.getCell(widget(restored, "y"))).isPresent();
        assertThat(toolbarButton(restored, widget(restored, "y"), "Move backward").isEnabled()).isFalse();
        DashboardSection team = restored.getSections().get(0);
        assertThat(team.getGrid().getChildren()).hasSize(1);
        assertThat(widget(restored, "y").getSection()).isEmpty();
    }

    @Test
    void setLayout_toleratesCatalogChanges() {
        DashboardLayout saved = new DashboardLayout(List.of(
                DashboardLayout.Item.widget("gone", 2, 2),
                DashboardLayout.Item.widget("c", 1, 1),
                DashboardLayout.Item.widget("team", 1, 1),
                DashboardLayout.Item.section("x"),
                DashboardLayout.Item.section("tmp", DashboardLayout.Item.widget("a", 3, 1))), Set.of("y", "gone"));

        Dashboard dashboard = catalog(false);
        dashboard.add(keyed("new"));
        dashboard.setLayout(saved);

        // unknown/mismatched keys ignored, "y" stays removed, unlisted items kept in their current order
        assertThat(structure(dashboard)).containsExactly("c:1x1", "a:1x1", "b:1x1", "team[x]", "new:1x1");
        assertThat(dashboard.getWidgets()).noneMatch(w -> w.getItemKey().orElseThrow().equals("y"));
        assertThat(dashboard.getLayout().removed()).containsExactlyInAnyOrder("y", "gone");
    }

    @Test
    void setLayout_removesListedSectionWithItsWidgets() {
        Dashboard dashboard = catalog(false);
        DashboardSection team = dashboard.getSections().get(0);
        DashboardWidget x = widget(dashboard, "x");

        dashboard.setLayout(DashboardLayout.of(DashboardLayout.Item.widget("a", 1, 1))
                .withRemoved(List.of("team")));

        assertThat(structure(dashboard)).containsExactly("a:1x1", "b:1x1", "c:1x1");
        assertThat(team.getDashboard()).isEmpty();
        assertThat(team.getParent()).isEmpty();
        assertThat(x.getDashboard()).isEmpty();
        assertThat(dashboard.getLayout().removed()).containsExactly("team");
    }

    @Test
    void removedKeys_followUserRemovalsAndReAdds() {
        Dashboard dashboard = catalog(true);
        DashboardSection team = dashboard.getSections().get(0);

        toolbarButton(dashboard, team, "Remove").click();
        assertThat(dashboard.getLayout().removed()).containsExactly("team", "x", "y");

        dashboard.add(team);
        assertThat(dashboard.getLayout().removed()).isEmpty();

        dashboard.remove(widget(dashboard, "a"));
        assertThat(dashboard.getLayout().removed()).as("programmatic removal is not a user choice").isEmpty();
    }

    @Test
    void dashboardLayout_validatesAndSerializes() throws Exception {
        assertThatIllegalArgumentException().isThrownBy(() -> DashboardLayout.Item.widget(" ", 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> DashboardLayout.Item.widget("a", 0, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> DashboardLayout.Item.section("s",
                DashboardLayout.Item.section("t")));
        assertThatIllegalArgumentException().isThrownBy(() -> new DashboardLayout.Item("a", false, 1, 1,
                List.of(DashboardLayout.Item.widget("b", 1, 1))));
        assertThatIllegalArgumentException().isThrownBy(() -> DashboardLayout.of(
                DashboardLayout.Item.widget("a", 1, 1),
                DashboardLayout.Item.section("s", DashboardLayout.Item.widget("a", 1, 1))));

        DashboardLayout layout = catalog(false).getLayout().withRemoved(List.of("old"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(layout);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertThat(in.readObject()).isEqualTo(layout);
        }
    }

    @Test
    void builders_supportItemKeysAndLayout() {
        DashboardLayout saved = DashboardLayout.of(DashboardLayout.Item.widget("b", 2, 1),
                DashboardLayout.Item.widget("a", 1, 1));

        Dashboard dashboard = Components.dashboard()
                .add(Components.dashboardWidget().title("A").itemKey("a").build(),
                        Components.dashboardWidget().title("B").itemKey(" b ").build())
                .layout(null)
                .layout(saved)
                .build();

        assertThat(structure(dashboard)).containsExactly("b:2x1", "a:1x1");
        assertThat(dashboard.getLayout()).isEqualTo(saved);
    }

    @Test
    void builders_configureSections() {
        DashboardWidget x = keyed("x");
        Span badge = new Span("3");
        DashboardSection team = Components.dashboardSection()
                .title("Team").itemKey("team").headerContent(badge).add(x).styleName(CssClasses.CLASS_MY_TEAM)
                .build();
        Dashboard dashboard = Components.dashboard().add(keyed("a")).addSection(team)
                .layout(DashboardLayout.of(DashboardLayout.Item.section("team", DashboardLayout.Item.widget("x", 2, 1)),
                        DashboardLayout.Item.widget("a", 1, 1)))
                .build();

        assertThat(team.getHeaderTitle()).isEqualTo("Team");
        assertThat(team.getHeaderContent().getChildren()).containsExactly(badge);
        assertThat(team.getClassNames()).contains("my-team");
        assertThat(structure(dashboard)).containsExactly("team[x]", "a:1x1");
        assertThat(x.getColspan()).isEqualTo(2);

        Components.configure(team).itemKey("crew");
        assertThat(DashboardSection.builder().build().getItemKey()).isEmpty();
        assertThat(dashboard.getLayout().items().get(0).key()).isEqualTo("crew");
    }

    // ---------------------------------------------------------------------
    // Builders
    // ---------------------------------------------------------------------

    @Test
    void builders_configureDashboardAndWidgets() {
        AtomicBoolean postProcessed = new AtomicBoolean();
        Span chart = new Span("chart");
        DashboardWidget revenue = Components.dashboardWidget()
                .title("Revenue").content(chart).colspan(2).rowspan(2).build();
        DashboardWidget orders = DashboardWidget.builder().title("Orders").build();

        Dashboard dashboard = Components.dashboard()
                .columns(1).columns(ViewMode.TABLET, 2).columns(ViewMode.DESKTOP, 4)
                .minimumRowHeight("8rem").gap("1.5rem").denseLayout(true).editable(true)
                .add(revenue)
                .addSection("Operations", orders)
                .withItemMovedListener(e -> { })
                .withBuildPostProcessor(d -> postProcessed.set(true))
                .build();

        assertThat(postProcessed).isTrue();
        assertThat(revenue.getHeaderTitle()).isEqualTo("Revenue");
        assertThat(revenue.getContent().getChildren()).containsExactly(chart);
        assertThat(revenue.getRowspan()).isEqualTo(2);
        assertThat(dashboard.getColumns(ViewMode.DESKTOP)).isEqualTo(4);
        assertThat(dashboard.isEditable()).isTrue();
        assertThat(dashboard.isDenseLayout()).isTrue();
        assertThat(dashboard.getMinimumRowHeight()).isEqualTo("8rem");
        assertThat(dashboard.getSections()).singleElement()
                .satisfies(s -> assertThat(s.getHeaderTitle()).isEqualTo("Operations"));
        assertThat(dashboard.getWidgets()).containsExactly(revenue, orders);

        Components.configure(dashboard).editable(false);
        Components.configure(revenue).colspan(1);
        assertThat(dashboard.isEditable()).isFalse();
        assertThat(dashboard.getCell(revenue).orElseThrow().getClassNames()).contains("lg:col-span-3");
    }

    private static Button toolbarButton(Dashboard dashboard, Component item, String label) {
        Div cell = dashboard.getCell(item).orElseThrow();
        return cell.getChildren()
                .filter(c -> c instanceof Div d && d.getClassNames().contains(CssClasses.CLASS_DASHBOARD_TOOLBAR))
                .flatMap(Component::getChildren)
                .filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> label.equals(b.getElement().getAttribute("aria-label")))
                .findFirst().orElse(null);
    }
}
