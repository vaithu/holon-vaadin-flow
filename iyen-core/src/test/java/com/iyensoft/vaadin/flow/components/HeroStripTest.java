package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.vaadin.flow.component.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HeroStripTest {
    @Test
    void summaryUsesOneHeadlineAndBoundedSupportingColumns() {
        HeroStrip strip = Components.heroStrip().summary()
                .cell(cell -> cell.header("Total").content("100"))
                .cell(cell -> cell.header("Available").content("4"))
                .cell(cell -> cell.header("Reserved").content("1"))
                .cell(cell -> cell.header("Inspection").content("1")).build();
        var metrics = findNestedChildren(strip, com.vaadin.flow.component.html.Div.class).stream()
                .filter(component -> component.hasClassName(CssClasses.CLASS_HSTRIP_METRICS)).findFirst().orElseThrow();
        assertThat(strip.hasClassName(CssClasses.CLASS_HSTRIP_SUMMARY)).isTrue();
        assertThat(metrics.getStyle().get("--hstrip-metric-columns")).isEqualTo("3");
        strip.setSummary(false);
        assertThat(strip.hasClassName(CssClasses.CLASS_HSTRIP_SUMMARY)).isFalse();
    }

    @Test
    void metricCountProvidesBoundedPhoneColumnsWithoutChangingDesktopColumns() {
        HeroStrip strip = Components.heroStrip()
                .cell(cell -> cell.header("Price").content("100"))
                .cell(cell -> cell.header("Weight").content("20"))
                .cell(cell -> cell.header("Purity").content("18"))
                .cell(cell -> cell.header("Stock").content("5")).build();
        var metrics = findNestedChildren(strip, com.vaadin.flow.component.html.Div.class).stream()
                .filter(component -> component.hasClassName(CssClasses.CLASS_HSTRIP_METRICS)).findFirst().orElseThrow();
        assertThat(metrics.getStyle().get("--hstrip-metric-columns")).isEqualTo("3");
        assertThat(metrics.getStyle().get("--hstrip-grid-template-columns")).isEqualTo("repeat(4, 1fr)");
    }


    @Test
    void setCells_empty_addsConfiguredEmptyStateOnlyWhenRequired() {
        HeroStrip strip = new HeroStrip(HeroStrip.Variant.DEFAULT);

        assertThat(findNestedChildren(strip, Empty.class)).isEmpty();

        strip.setEmptyState("No hero metrics available");
        strip.setCells(List.of());

        List<Empty> emptyStates = findNestedChildren(strip, Empty.class);
        assertThat(emptyStates).hasSize(1);
        assertThat(emptyStates.get(0).getEmptyTitle()).isNotNull();
        assertThat(emptyStates.get(0).getEmptyTitle().getText()).isEqualTo("No hero metrics available");
    }

    @Test
    void setCells_nonEmpty_removesPreviouslyRenderedEmptyState() {
        HeroStrip strip = new HeroStrip(HeroStrip.Variant.DEFAULT);
        strip.setEmptyState("No hero metrics available");
        strip.setCells(List.of());

        strip.setCells(List.of(new HeroStrip.Cell("Open AR", "10", "1 overdue", false, HeroStrip.ValueVariant.OK)));

        assertThat(findNestedChildren(strip, Empty.class)).isEmpty();
    }

    @Test
    void setCells_emptyWithoutConfiguredTitle_doesNotAddEmptyState() {
        HeroStrip strip = new HeroStrip(HeroStrip.Variant.DEFAULT);

        strip.setCells(List.of());

        assertThat(findNestedChildren(strip, Empty.class)).isEmpty();
    }

    private static <T extends Component> List<T> findNestedChildren(Component root, Class<T> type) {
        return root.getChildren()
                .flatMap(child -> java.util.stream.Stream.concat(
                        type.isInstance(child) ? java.util.stream.Stream.of(type.cast(child)) : java.util.stream.Stream.empty(),
                        findNestedChildren(child, type).stream()))
                .toList();
    }
}
