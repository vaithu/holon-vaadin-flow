package com.iyensoft.vaadin.flow.components;

import java.util.Arrays;
import java.util.Optional;

/**
 * Preset footprints of a {@link DashboardWidget} in the {@link Dashboard} grid.
 *
 * <p>Presets express intent ("a KPI tile", "a main chart", "a full-width banner") instead of raw
 * column / row numbers. Spans are always clamped to the columns available at the current
 * breakpoint, so on a phone every preset collapses to a single full-width column.
 *
 * <pre>{@code
 * Components.dashboardWidget().title("Revenue").size(WidgetSize.LARGE).content(chart).build();
 * }</pre>
 *
 * <p>For uncommon footprints use {@link DashboardWidget#setColspan(int)} and
 * {@link DashboardWidget#setRowspan(int)} directly.
 */
public enum WidgetSize {

    /** 1 column x 1 row: KPI tiles, small stats. This is the default size. */
    SMALL(1, 1),

    /** 2 columns x 1 row: secondary charts, short tables. */
    MEDIUM(2, 1),

    /** 2 columns x 2 rows: the main chart of a dashboard. */
    LARGE(2, 2),

    /** 1 column x 2 rows: lists, feeds, summaries. */
    TALL(1, 2),

    /** 3 columns x 1 row: wide tables and grids. */
    WIDE(3, 1),

    /** The full row at every breakpoint: hero strips, banners, notes. */
    FULL(Dashboard.GRID_TRACKS, 1);

    private final int colspan;
    private final int rowspan;

    WidgetSize(int colspan, int rowspan) {
        this.colspan = colspan;
        this.rowspan = rowspan;
    }

    /** Returns the column span of this preset (before clamping to the available columns). */
    public int getColspan() {
        return colspan;
    }

    /** Returns the row span of this preset. */
    public int getRowspan() {
        return rowspan;
    }

    /**
     * Returns the preset matching the given spans, if any.
     *
     * @param colspan the column span
     * @param rowspan the row span
     * @return the matching preset, empty for a custom footprint
     */
    public static Optional<WidgetSize> of(int colspan, int rowspan) {
        return Arrays.stream(values()).filter(s -> s.colspan == colspan && s.rowspan == rowspan).findFirst();
    }
}
