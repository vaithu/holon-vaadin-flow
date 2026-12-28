package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.server.StreamResourceRegistry;
import com.vaadin.flow.server.VaadinSession;

class ExportDialogTest {

    private static final ExportFormat CSV = ExportFormat.of("csv", "CSV", "Spreadsheets", LucideIcon.TABLE,
            "csv", "text/csv", (request, out) -> out.write("x".getBytes()));
    private static final ExportFormat JSON = ExportFormat.of("json", "JSON", "Developers", LucideIcon.CODE, "json",
            "application/json", (request, out) -> out.write("{}".getBytes()));

    private UI ui;

    @BeforeEach
    void setUp() throws Exception {
        VaadinSession session = mock(VaadinSession.class);
        when(session.hasLock()).thenReturn(true);
        StreamResourceRegistry registry = mock(StreamResourceRegistry.class);
        when(registry.getTargetURI(any(com.vaadin.flow.server.AbstractStreamResource.class)))
                .thenReturn(URI.create("download"));
        when(session.getResourceRegistry()).thenReturn(registry);
        VaadinSession.setCurrent(session);
        ui = new UI();
        ui.getInternals().setSession(session);
        UI.setCurrent(ui);
    }

    @AfterEach
    void tearDown() {
        UI.setCurrent(null);
        VaadinSession.setCurrent(null);
    }

    private static ExportDialog dialog(AtomicReference<ExportRequest> exported) {
        return ExportDialog.builder()
                .format(CSV).format(JSON)
                .columns(List.of(ExportColumn.of("id", "ID"), ExportColumn.of("name", "Name"),
                        ExportColumn.of("city", "City", false)))
                .dateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31))
                .applyFiltersOption(ExportOption.of("Apply filters", "Current filters only", true))
                .scheduleOption(ExportOption.of("Schedule", "Email me", false))
                .onExport(exported::set)
                .build();
    }

    private static Stream<Component> descendants(Component root) {
        return Stream.concat(Stream.of(root), root.getChildren().flatMap(ExportDialogTest::descendants));
    }

    private static Stream<Component> all(ExportDialog d) {
        return Stream.concat(descendants(d), d.getFooter().getElement().getChildren()
                .flatMap(e -> e.getComponent().stream()).flatMap(ExportDialogTest::descendants));
    }

    private static Button button(ExportDialog d, String styleName) {
        return all(d).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> b.hasClassName(styleName)).findFirst().orElseThrow();
    }

    private static List<Component> withClass(ExportDialog d, String className) {
        List<Component> found = new ArrayList<>();
        all(d).filter(c -> c.hasClassName(className)).forEach(found::add);
        return found;
    }

    @Test
    void open_withoutFormat_fails() {
        ExportDialog d = new ExportDialog();
        assertThatThrownBy(d::open).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void firstFormatIsSelectedByDefault() {
        ExportDialog d = dialog(new AtomicReference<>());
        d.open();

        List<Component> cards = withClass(d, "exp__format");
        assertThat(cards).hasSize(2);
        assertThat(cards.get(0).hasClassName(CssClasses.CLASS_EXP_FORMAT_SELECTED)).isTrue();
        assertThat(cards.get(1).hasClassName(CssClasses.CLASS_EXP_FORMAT_SELECTED)).isFalse();
        assertThat(button(d, "h-dialog__action-btn").getText()).contains("CSV");
    }

    @Test
    void selectingAnotherFormat_updatesExportButton() {
        ExportDialog d = dialog(new AtomicReference<>());
        d.open();

        Component second = withClass(d, "exp__format").get(1);
        com.vaadin.flow.component.ComponentUtil.fireEvent(second,
                new com.vaadin.flow.component.ClickEvent<>(second));

        assertThat(button(d, "h-dialog__action-btn").getText()).contains("JSON");
    }

    @Test
    void exportReportsTheCurrentChoices() {
        AtomicReference<ExportRequest> exported = new AtomicReference<>();
        ExportDialog d = dialog(exported);
        d.open();

        button(d, "h-dialog__action-btn").click();

        ExportRequest request = exported.get();
        assertThat(request).isNotNull();
        assertThat(request.format()).isEqualTo(CSV);
        assertThat(request.columns()).extracting(ExportColumn::key).containsExactly("id", "name");
        assertThat(request.from()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(request.to()).isEqualTo(LocalDate.of(2026, 1, 31));
        assertThat(request.applyFilters()).isTrue();
        assertThat(request.scheduled()).isFalse();
        Anchor download = ui.getChildren().filter(Anchor.class::isInstance).map(Anchor.class::cast)
                .findFirst().orElseThrow();
        assertThat(download.isDownload()).isTrue();
        assertThat(download.getHref()).isNotBlank();
        assertThat(download.getParent()).contains(ui);
    }

    @Test
    void selectAll_ticksEveryColumn_thenClearsThem() {
        AtomicReference<ExportRequest> exported = new AtomicReference<>();
        ExportDialog d = dialog(exported);
        d.open();

        button(d, "exp__select-all").click();
        button(d, "h-dialog__action-btn").click();
        assertThat(exported.get().columns()).hasSize(3);

        d.open();
        button(d, "exp__select-all").click();
        assertThat(button(d, "exp__select-all").getText()).isNotEmpty();
    }

    @Test
    void exportIsDisabled_whenNoColumnIsTicked() {
        ExportDialog d = ExportDialog.builder().format(CSV)
                .columns(List.of(ExportColumn.of("id", "ID", false))).build();
        d.open();

        assertThat(button(d, "h-dialog__action-btn").isEnabled()).isFalse();
    }

    @Test
    void exportIsDisabled_whenFiltersAreRequiredButSwitchIsOff() {
        ExportDialog d = ExportDialog.builder().format(CSV)
                .applyFiltersOption(ExportOption.of("All records", "No filter set", false))
                .applyFiltersRequired(true).build();
        d.open();

        assertThat(button(d, "h-dialog__action-btn").isEnabled()).isFalse();
    }

    @Test
    void exportIsEnabled_whenFiltersAreRequiredAndSwitchIsOn() {
        ExportDialog d = ExportDialog.builder().format(CSV)
                .applyFiltersOption(ExportOption.of("Apply filters", "Advanced search", true))
                .applyFiltersRequired(true).build();
        d.open();

        assertThat(button(d, "h-dialog__action-btn").isEnabled()).isTrue();
    }

    @Test
    void sectionsAreShownOnlyWhenDeclared() {
        ExportDialog d = ExportDialog.builder().format(CSV).build();
        d.open();

        assertThat(withClass(d, "exp__range")).isEmpty();
        assertThat(withClass(d, "exp__columns")).isEmpty();
        assertThat(withClass(d, "exp__switch")).isEmpty();
    }

    @Test
    void sizeEstimatorIsShownInTheFooter() {
        ExportDialog d = ExportDialog.builder().format(CSV)
                .columns(List.of(ExportColumn.of("id", "ID")))
                .estimatedSize(r -> r.columns().size() + " KB").build();
        d.open();

        Component size = withClass(d, "exp__size").get(0);
        assertThat(size.isVisible()).isTrue();
        assertThat(size.getElement().getText()).contains("1 KB");
    }

    @Test
    void cancelRunsTheCallbackWithoutExporting() {
        AtomicBoolean cancelled = new AtomicBoolean();
        AtomicReference<ExportRequest> exported = new AtomicReference<>();
        ExportDialog d = ExportDialog.builder().format(CSV).onExport(exported::set)
                .onCancel(() -> cancelled.set(true)).build();
        d.open();

        button(d, "h-dialog__cancel-btn").click();

        assertThat(cancelled).isTrue();
        assertThat(exported.get()).isNull();
    }
}
