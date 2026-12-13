package com.iyensoft.vaadin.flow.test;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing.Presentation;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing.Row;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing.Summary;
import com.vaadin.flow.data.provider.Query;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestThresholdListing {

    @Test
    void breakdownCalculatesPositionsAndMapsSemanticAccents() {
        Row row = breakdown(8, 40, 80, AccentColor.WARNING);
        assertThat(row.currentPercent()).isEqualTo(10);
        assertThat(row.thresholdPercent()).isEqualTo(50);
        assertThat(row.toneName()).isEqualTo("warning");
        assertThat(breakdown(200, 150, 100, AccentColor.INFO).currentPercent()).isEqualTo(100);
        assertThat(breakdown(200, 150, 100, AccentColor.INFO).thresholdPercent()).isEqualTo(100);
        assertThat(breakdown(0, 0, 1, null).toneName()).isEqualTo("neutral");
        assertThat(breakdown(0, 0, 1, AccentColor.ERROR).toneName()).isEqualTo("error");
        assertThat(breakdown(0, 0, 1, AccentColor.SUCCESS).toneName()).isEqualTo("success");
    }

    @Test
    void rejectsInvalidNumbersAndNonSemanticAccents() {
        for (double invalid : new double[] { -1, Double.NaN, Double.POSITIVE_INFINITY }) {
            assertThatThrownBy(() -> breakdown(invalid, 40, 80, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> breakdown(8, invalid, 80, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> breakdown(8, 40, invalid, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> breakdown(8, 40, 0, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> breakdown(8, 40, 80, AccentColor.PURPLE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void optionalStringsAreNormalizedAndPercentagesValidated() {
        Row row = Row.breakdown(null, "Title", null, 0, 0, 1, "0", null, "0", null, null);
        assertThat(row.hasContextMark()).isFalse();
        assertThat(row.hasContext()).isFalse();
        assertThat(row.hasMetric()).isFalse();
        assertThat(row.hasPrimaryAction()).isFalse();
        assertThat(row.barDescription()).contains("threshold 0");
        assertThatThrownBy(() -> new Row("", "Title", "", "", "0", "", 101,
                "0", "", 0, "", "", "", "", ThresholdAlertListing.Severity.NEUTRAL, "", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void buildsBreakdownWithLazyFetchAndRefreshingSummary() {
        AtomicInteger offset = new AtomicInteger(-1);
        AtomicInteger limit = new AtomicInteger(-1);
        AtomicReference<Summary> summary = new AtomicReference<>(new Summary("Total", "12", "Need 68 more"));
        var component = Components.thresholdListing()
                .presentation(Presentation.BREAKDOWN)
                .title("Example")
                .height("280px")
                .headers("Location", "On hand", "Level", "Status")
                .summary(AccentColor.WARNING, summary::get)
                .fetch((query, text, sort) -> {
                    offset.set(query.getOffset());
                    limit.set(query.getLimit());
                    return Stream.of(breakdown(8, 40, 80, AccentColor.WARNING));
                })
                .build();
        var bundle = component.listing();
        assertThat(bundle.grid().getColumns()).hasSize(1);
        var column = bundle.grid().getColumnByKey("title");
        assertThat(column.isSortable()).isFalse();
        assertThat(bundle.grid().getHeight()).isEqualTo("280px");
        assertThat(bundle.grid().getFooterRows().getFirst().getCell(column).getText())
                .isEqualTo("Total · 12 · Need 68 more");
        bundle.grid().getDataProvider().fetch(new Query<>(20, 5, null, null, null)).toList();
        assertThat(offset.get()).isEqualTo(20);
        assertThat(limit.get()).isEqualTo(6); // ListingBundle probes one extra row for lazy paging.
        summary.set(new Summary("Total", "20", "Updated"));
        bundle.refreshSummaryFooter();
        assertThat(bundle.grid().getFooterRows()).hasSize(1);
        assertThat(bundle.grid().getFooterRows().getFirst().getCell(column).getText())
                .isEqualTo("Total · 20 · Updated");
    }

    @Test
    void validatesConfigurationAndPreservesAlertDecorator() {
        assertThatThrownBy(() -> Components.thresholdListing().build()).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Components.thresholdListing()
                .fetch((query, text, sort) -> Stream.empty())
                .summary(null, () -> new Summary("Total", "0", ""))
                .build()).isInstanceOf(IllegalStateException.class);
        var component = Components.thresholdListing()
                .fetch((query, text, sort) -> Stream.empty()).build();
        assertThat(component.listing().grid().getColumnByKey("code")).isNotNull();
        assertThat(component.getClassNames()).contains("threshold-alert-listing");
        assertThatThrownBy(() -> Components.thresholdAlertListing(component.listing(), "missing", (row, action) -> {}))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("missing");
    }

    private static Row breakdown(double value, double threshold, double scale, AccentColor accent) {
        return Row.breakdown("A", "Example", "Detail", value, threshold, scale,
                "8", "units", "40", "Status", accent);
    }
}
