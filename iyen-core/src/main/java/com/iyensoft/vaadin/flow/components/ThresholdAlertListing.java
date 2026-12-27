package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.function.SerializableBiConsumer;
import com.vaadin.flow.function.SerializableSupplier;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;

import java.io.Serializable;
import java.util.Map;
import java.util.Objects;

/**
 * Presents threshold comparisons as compact breakdowns or richer alert rows inside a {@link ListingBundle}.
 *
 * <p>The bundle owns querying, search, lazy loading, and database integration. This component only adapts its
 * configured data column to a Lit template; applications provide the row mapping and action callbacks.
 * Use {@link Components#thresholdListing()} to declare either presentation and its lazy data source.</p>
 */
@StyleSheet("context://threshold-alert-listing.css")
@StyleSheet("context://threshold-breakdown-listing.css")
public final class ThresholdAlertListing extends Div {

    /** Two presentations of the same threshold row data, on the same lazy listing infrastructure. */
    public enum Presentation {
        ALERT, BREAKDOWN
    }

    public enum Severity {
        CRITICAL("critical", "×"),
        WARNING("warning", "!"),
        OVERSTOCK("overstock", "↑"),
        NEUTRAL("neutral", "•"),
        SUCCESS("success", "✓"),
        INFO("info", "i");

        private final String cssName;
        private final String mark;

        Severity(String cssName, String mark) {
            this.cssName = cssName;
            this.mark = mark;
        }

        public String cssName() {
            return cssName;
        }

        public String mark() {
            return mark;
        }

        static Severity fromAccent(AccentColor accent) {
            if (accent == null) {
                return NEUTRAL;
            }
            return switch (accent) {
                case SUCCESS -> SUCCESS;
                case WARNING -> WARNING;
                case ERROR -> CRITICAL;
                case INFO -> INFO;
                default -> throw new IllegalArgumentException("Use a semantic threshold accent: " + accent);
            };
        }
    }

    public enum Action {
        PRIMARY, SECONDARY
    }

    /**
     * Display data for one alert row. Both bar positions are percentages in the 0–100 range.
     * Blank optional strings omit their corresponding content.
     */
    public record Row(
            String code,
            String title,
            String contextMark,
            String context,
            String currentValue,
            String currentCaption,
            double currentPercent,
            String thresholdValue,
            String thresholdCaption,
            double thresholdPercent,
            String metricValue,
            String metricCaption,
            String impactValue,
            String impactCaption,
            Severity severity,
            String primaryAction,
            String secondaryAction) implements Serializable {

        public Row {
            Objects.requireNonNull(title, "title must not be null");
            Objects.requireNonNull(currentValue, "currentValue must not be null");
            Objects.requireNonNull(thresholdValue, "thresholdValue must not be null");
            Objects.requireNonNull(severity, "severity must not be null");
            validatePercent("currentPercent", currentPercent);
            validatePercent("thresholdPercent", thresholdPercent);
            code = nonNull(code);
            contextMark = nonNull(contextMark);
            context = nonNull(context);
            currentCaption = nonNull(currentCaption);
            thresholdCaption = nonNull(thresholdCaption);
            metricValue = nonNull(metricValue);
            metricCaption = nonNull(metricCaption);
            impactValue = nonNull(impactValue);
            impactCaption = nonNull(impactCaption);
            primaryAction = nonNull(primaryAction);
            secondaryAction = nonNull(secondaryAction);
        }

        /**
         * Creates a compact breakdown row with both positions calculated against one positive scale.
         * Formatting and status decisions belong to the application, not the renderer.
         */
        public static Row breakdown(String mark, String title, String detail,
                double value, double threshold, double scaleMaximum, String formattedValue,
                String valueCaption, String formattedThreshold, String status, AccentColor accent) {
            if (!Double.isFinite(value) || value < 0 || !Double.isFinite(threshold) || threshold < 0
                    || !Double.isFinite(scaleMaximum) || scaleMaximum <= 0) {
                throw new IllegalArgumentException("Values must be finite and non-negative with a positive scale");
            }
            return new Row("", title, mark, detail, formattedValue, valueCaption,
                    Math.min(1, value / scaleMaximum) * 100, formattedThreshold, "",
                    Math.min(1, threshold / scaleMaximum) * 100, status, "", "", "",
                    Severity.fromAccent(accent), "", "");
        }

        private static void validatePercent(String name, double value) {
            if (!Double.isFinite(value) || value < 0 || value > 100) {
                throw new IllegalArgumentException(name + " must be between 0 and 100");
            }
        }

        private static String nonNull(String value) {
            return value == null ? "" : value;
        }

        public boolean hasCode() { return !code.isBlank(); }
        public boolean hasContext() { return !context.isBlank(); }
        public boolean hasContextMark() { return !contextMark.isBlank(); }
        public boolean hasCurrentCaption() { return !currentCaption.isBlank(); }
        public boolean hasMetric() { return !metricValue.isBlank() || !metricCaption.isBlank(); }
        public boolean hasImpact() { return !impactValue.isBlank() || !impactCaption.isBlank(); }
        public boolean hasPrimaryAction() { return !primaryAction.isBlank(); }
        public boolean hasSecondaryAction() { return !secondaryAction.isBlank(); }
        public String severityName() { return severity.cssName(); }
        public String severityMark() { return severity.mark(); }
        public String toneName() {
            return switch (severity) {
                case CRITICAL -> "error";
                case OVERSTOCK, INFO -> "info";
                default -> severity.cssName();
            };
        }
        public String barDescription() {
            return currentValue + " " + currentCaption + "; threshold " + thresholdValue + " " + thresholdCaption;
        }

        public String getCode() { return code; }
        public String getTitle() { return title; }
        public String getContextMark() { return contextMark; }
        public String getContext() { return context; }
        public String getCurrentValue() { return currentValue; }
        public String getCurrentCaption() { return currentCaption; }
        public double getCurrentPercent() { return currentPercent; }
        public String getThresholdValue() { return thresholdValue; }
        public String getThresholdCaption() { return thresholdCaption; }
        public double getThresholdPercent() { return thresholdPercent; }
        public String getMetricValue() { return metricValue; }
        public String getMetricCaption() { return metricCaption; }
        public String getImpactValue() { return impactValue; }
        public String getImpactCaption() { return impactCaption; }
        public String getSeverity() { return severityName(); }
        public String getMark() { return severityMark(); }
        public String getPrimaryAction() { return primaryAction; }
        public String getSecondaryAction() { return secondaryAction; }
    }

    private final ListingBundle<Row> listing;

    private ThresholdAlertListing(ListingBundle<Row> listing) {
        this.listing = Objects.requireNonNull(listing, "listing must not be null");
        addClassName(CssClasses.CLASS_THRESHOLD_LISTING);
        add(listing);
    }

    private ThresholdAlertListing(
            ListingBundle<Row> listing,
            String columnKey,
            SerializableBiConsumer<Row, Action> actionHandler) {
        this(listing);
        Objects.requireNonNull(columnKey, "columnKey must not be null");
        Objects.requireNonNull(actionHandler, "actionHandler must not be null");

        var column = listing.grid().getColumnByKey(columnKey);
        if (column == null) {
            throw new IllegalArgumentException("No listing column has key: " + columnKey);
        }

        column.setHeader("").setSortable(false).setResizable(false).setFlexGrow(1);
        column.setRenderer(LitRendererBuilder.<Row>create()
                .html("""
                        <article class="%s %s${item.severity}">
                          <span class="%s" aria-hidden="true">${item.mark}</span>
                          <div class="%s">
                            <span class="%s" ?hidden="${!item.hasCode}">${item.code}</span>
                            <span class="%s">${item.title}</span>
                            <span class="%s" ?hidden="${!item.hasContext}">
                              <span class="%s" ?hidden="${!item.hasContextMark}">${item.contextMark}</span>
                              ${item.context}
                            </span>
                          </div>
                          <div class="%s">
                            <span class="%s">${item.currentValue}</span>
                            <span class="%s" ?hidden="${!item.hasCurrentCaption}">${item.currentCaption}</span>
                          </div>
                          <div class="%s" role="img" aria-label="${item.barDescription}">
                            <span class="%s" style="--threshold-alert-fill-width:${item.currentPercent}%%"></span>
                            <span class="%s" style="--threshold-alert-marker-position:${item.thresholdPercent}%%"></span>
                          </div>
                          <div class="%s">
                            <span class="%s">${item.thresholdValue}</span>
                            <span class="%s">${item.thresholdCaption}</span>
                          </div>
                          <div class="%s" ?hidden="${!item.hasMetric}">
                            <span class="%s">${item.metricValue}</span>
                            <span class="%s">${item.metricCaption}</span>
                          </div>
                          <div class="%s" ?hidden="${!item.hasImpact}">
                            <span class="%s">${item.impactValue}</span>
                            <span class="%s">${item.impactCaption}</span>
                          </div>
                          <div class="%s">
                            <button class="%s"
                                    ?hidden="${!item.hasPrimaryAction}"
                                    @click="${primaryAction}">${item.primaryAction}</button>
                            <button class="%s"
                                    ?hidden="${!item.hasSecondaryAction}"
                                    @click="${secondaryAction}">${item.secondaryAction}</button>
                          </div>
                        </article>
                        """.formatted(
                        CssClasses.CLASS_THRESHOLD_ALERT_ROW, CssClasses.CLASS_THRESHOLD_ALERT_ROW_2,
                        CssClasses.CLASS_THRESHOLD_ALERT_ICON, CssClasses.CLASS_THRESHOLD_ALERT_IDENTITY,
                        CssClasses.CLASS_THRESHOLD_ALERT_CODE, CssClasses.CLASS_THRESHOLD_ALERT_TITLE,
                        CssClasses.CLASS_THRESHOLD_ALERT_CONTEXT, CssClasses.CLASS_THRESHOLD_ALERT_CONTEXT_MARK,
                        CssClasses.CLASS_THRESHOLD_ALERT_CURRENT, CssClasses.CLASS_THRESHOLD_ALERT_VALUE,
                        CssClasses.CLASS_THRESHOLD_ALERT_CAPTION, CssClasses.CLASS_THRESHOLD_ALERT_METER,
                        CssClasses.CLASS_THRESHOLD_ALERT_FILL, CssClasses.CLASS_THRESHOLD_ALERT_MARKER,
                        CssClasses.CLASS_THRESHOLD_ALERT_THRESHOLD, CssClasses.CLASS_THRESHOLD_ALERT_VALUE,
                        CssClasses.CLASS_THRESHOLD_ALERT_CAPTION, CssClasses.CLASS_THRESHOLD_ALERT_METRIC,
                        CssClasses.CLASS_THRESHOLD_ALERT_VALUE, CssClasses.CLASS_THRESHOLD_ALERT_CAPTION,
                        CssClasses.CLASS_THRESHOLD_ALERT_IMPACT, CssClasses.CLASS_THRESHOLD_ALERT_VALUE,
                        CssClasses.CLASS_THRESHOLD_ALERT_CAPTION, CssClasses.CLASS_THRESHOLD_ALERT_ACTIONS,
                        CssClasses.CLASS_THRESHOLD_ALERT_ACTION, CssClasses.CLASS_THRESHOLD_ALERT_LINK))
                .withProperty("severity", Row::severityName)
                .withProperty("mark", Row::severityMark)
                .withProperty("code", Row::code)
                .withProperty("hasCode", Row::hasCode)
                .withProperty("title", Row::title)
                .withProperty("contextMark", Row::contextMark)
                .withProperty("hasContextMark", Row::hasContextMark)
                .withProperty("context", Row::context)
                .withProperty("hasContext", Row::hasContext)
                .withProperty("currentValue", Row::currentValue)
                .withProperty("currentCaption", Row::currentCaption)
                .withProperty("hasCurrentCaption", Row::hasCurrentCaption)
                .withProperty("currentPercent", Row::currentPercent)
                .withProperty("thresholdValue", Row::thresholdValue)
                .withProperty("thresholdCaption", Row::thresholdCaption)
                .withProperty("thresholdPercent", Row::thresholdPercent)
                .withProperty("metricValue", Row::metricValue)
                .withProperty("metricCaption", Row::metricCaption)
                .withProperty("hasMetric", Row::hasMetric)
                .withProperty("impactValue", Row::impactValue)
                .withProperty("impactCaption", Row::impactCaption)
                .withProperty("hasImpact", Row::hasImpact)
                .withProperty("primaryAction", Row::primaryAction)
                .withProperty("hasPrimaryAction", Row::hasPrimaryAction)
                .withProperty("secondaryAction", Row::secondaryAction)
                .withProperty("hasSecondaryAction", Row::hasSecondaryAction)
                .withProperty("barDescription", Row::barDescription)
                .withFunction("primaryAction", (item, ignored) -> actionHandler.accept(item, Action.PRIMARY))
                .withFunction("secondaryAction", (item, ignored) -> actionHandler.accept(item, Action.SECONDARY))
                .styleSheet("threshold-alert-listing.css")
                .build());

        addClassName(CssClasses.CLASS_THRESHOLD_ALERT_LISTING);
        listing.addClassName(CssClasses.CLASS_THRESHOLD_ALERT_LISTING_BUNDLE);
        listing.grid().addClassName(CssClasses.CLASS_THRESHOLD_ALERT_LISTING_GRID);
    }

    /**
     * Decorates one column of a database-backed or otherwise lazy {@link ListingBundle}.
     *
     * @param listing the bundle that owns fetching and search
     * @param columnKey the key of the column to render as an alert row
     * @param actionHandler handles the primary or secondary action for an item
     * @return the alert listing component
     */
    public static ThresholdAlertListing of(
            ListingBundle<Row> listing,
            String columnKey,
            SerializableBiConsumer<Row, Action> actionHandler) {
        return new ThresholdAlertListing(listing, columnKey, actionHandler);
    }

    public ListingBundle<Row> listing() {
        return listing;
    }

    /**
     * Fluent declaration of an alert or compact breakdown. Creates and owns its ListingBundle,
     * Lit renderers, column sizing, empty states and summary wiring.
     */
    public static final class Builder {
        private Presentation presentation = Presentation.ALERT;
        private String title;
        private String search;
        private String identityHeader = LocalizationProvider.localize(
                "Item", "threshold_alert_listing.identity_header");
        private String valueHeader = LocalizationProvider.localize(
                "Value", "threshold_alert_listing.value_header");
        private String meterHeader = LocalizationProvider.localize(
                "Level / threshold", "threshold_alert_listing.meter_header");
        private String statusHeader = LocalizationProvider.localize(
                "Status", "threshold_alert_listing.status_header");
        private String height;
        private ListingBundleConfigurer.FetchCallback<Row> fetch;
        private SerializableSupplier<Summary> summary;
        private AccentColor summaryAccent;
        private SerializableBiConsumer<Row, Action> actionHandler;

        Builder() {
        }

        public Builder presentation(Presentation presentation) {
            this.presentation = Objects.requireNonNull(presentation, "presentation must not be null");
            return this;
        }

        public Builder title(String title) {
            this.title = Objects.requireNonNull(title, "title must not be null");
            return this;
        }

        public Builder search(String placeholder) {
            search = Objects.requireNonNull(placeholder, "placeholder must not be null");
            return this;
        }

        public Builder headers(String identity, String value, String meter, String status) {
            identityHeader = Objects.requireNonNull(identity, "identity must not be null");
            valueHeader = Objects.requireNonNull(value, "value must not be null");
            meterHeader = Objects.requireNonNull(meter, "meter must not be null");
            statusHeader = Objects.requireNonNull(status, "status must not be null");
            return this;
        }

        /** Sets a bounded grid height; data remains lazy regardless of the viewport height. */
        public Builder height(String height) {
            this.height = Objects.requireNonNull(height, "height must not be null");
            return this;
        }

        public Builder fetch(ListingBundleConfigurer.FetchCallback<Row> fetch) {
            this.fetch = Objects.requireNonNull(fetch, "fetch must not be null");
            return this;
        }

        /** Report-wide summary, independent of the loaded page and current search. Breakdown presentation only. */
        public Builder summary(AccentColor accent, SerializableSupplier<Summary> supplier) {
            Severity.fromAccent(accent);
            summaryAccent = accent;
            summary = Objects.requireNonNull(supplier, "supplier must not be null");
            return this;
        }

        public Builder onAction(SerializableBiConsumer<Row, Action> handler) {
            actionHandler = Objects.requireNonNull(handler, "handler must not be null");
            return this;
        }

        public ThresholdAlertListing build() {
            Objects.requireNonNull(fetch, "A lazy fetch callback is required");
            boolean breakdown = presentation == Presentation.BREAKDOWN;
            if (!breakdown && summary != null) {
                throw new IllegalStateException("Summary requires the breakdown presentation");
            }
            var source = fetch;
            var handler = actionHandler;
            var builder = Components.listing(Row.class)
                    .columns(breakdown ? "title" : "code")
                    .virtualScroll().emptyState().noResultsState()
                    .fetch((query, text, sort) -> source.fetch(query, text, sort).peek(row -> {
                        if (!breakdown && handler == null
                                && (row.hasPrimaryAction() || row.hasSecondaryAction())) {
                            throw new IllegalStateException("An onAction handler is required for actionable rows");
                        }
                    }));
            if (search != null) {
                builder.search(search);
            }
            if (breakdown) {
                builder.withListingPostProcessor(listing -> configureBreakdown(listing.getGrid()));
            }
            if (summary != null) {
                var supplier = summary;
                builder.summaryFooterAccent(summaryAccent).summaryFooter(() -> {
                    Summary value = Objects.requireNonNull(supplier.get(), "summary must not be null");
                    return Map.of("title", value.label() + " · " + value.value() + " · " + value.status());
                });
            }
            ListingBundle<Row> bundle = builder.build();
            ThresholdAlertListing component = breakdown ? new ThresholdAlertListing(bundle)
                    : ThresholdAlertListing.of(bundle, "code", (row, action) -> {
                        if (handler == null) {
                            throw new IllegalStateException("An onAction handler is required for actionable rows");
                        }
                        handler.accept(row, action);
                    });
            if (breakdown) {
                bundle.addClassName(CssClasses.CLASS_THRESHOLD_BREAKDOWN_LISTING);
                bundle.grid().addClassName(CssClasses.CLASS_THRESHOLD_BREAKDOWN_GRID);
                Div header = new Div(new Span(identityHeader), new Span(valueHeader),
                        new Span(meterHeader), new Span(statusHeader));
                header.addClassName(CssClasses.CLASS_THRESHOLD_BREAKDOWN_HEADER);
                bundle.grid().getColumnByKey("title").setHeader(header);
            }
            if (height != null) {
                bundle.grid().setHeight(height);
            }
            if (title != null) {
                component.remove(bundle);
                component.add(Components.panel().header(title).content(bundle).build());
            }
            return component;
        }
    }

    /** Preformatted report-wide totals. The supplier must not total just the visible rows. */
    public record Summary(String label, String value, String status) implements Serializable {
        public Summary {
            Objects.requireNonNull(label, "label must not be null");
            Objects.requireNonNull(value, "value must not be null");
            Objects.requireNonNull(status, "status must not be null");
        }
    }

    private static void configureBreakdown(Grid<Row> grid) {
        grid.getColumns().forEach(column -> column.setSortable(false));
        grid.getColumnByKey("title").setFlexGrow(1).setRenderer(LitRendererBuilder.<Row>create()
                .html("""
                        <article class="%s">
                        <div class="%s">
                        <div class="%s">
                          <span class="%s" ?hidden="${!item.hasMark}">${item.mark}</span>
                          <div class="%s">
                            <span class="%s">${item.title}</span>
                            <span class="%s">${item.detail}</span>
                          </div>
                        </div>
                        <span class="%s">${item.value}</span>
                        </div>
                        <div class="%s">
                        <div class="%s" role="img" aria-label="${item.description}">
                          <span class="%s %s${item.tone}"
                                style="--threshold-meter-fill-width:${item.fill}%%"></span>
                          <span class="%s" style="--threshold-meter-marker-position:${item.threshold}%%"></span>
                        </div>
                        <span class="%s %s${item.tone}"
                              ?hidden="${!item.hasStatus}">${item.status}</span>
                        </div>
                        </article>
                        """.formatted(
                        CssClasses.CLASS_THRESHOLD_BREAKDOWN_ROW, CssClasses.CLASS_THRESHOLD_BREAKDOWN_MAIN,
                        CssClasses.CLASS_THRESHOLD_LOCATION, CssClasses.CLASS_THRESHOLD_LOCATION_AVATAR,
                        CssClasses.CLASS_THRESHOLD_LOCATION_TEXT, CssClasses.CLASS_THRESHOLD_LOCATION_NAME,
                        CssClasses.CLASS_THRESHOLD_LOCATION_DETAIL, CssClasses.CLASS_THRESHOLD_AMOUNT,
                        CssClasses.CLASS_THRESHOLD_BREAKDOWN_LEVEL, CssClasses.CLASS_THRESHOLD_METER,
                        CssClasses.CLASS_THRESHOLD_METER_FILL, CssClasses.CLASS_THRESHOLD_METER_FILL_2,
                        CssClasses.CLASS_THRESHOLD_METER_MARKER, CssClasses.CLASS_THRESHOLD_STATUS,
                        CssClasses.CLASS_THRESHOLD_STATUS_2))
                .withProperty("mark", Row::contextMark).withProperty("hasMark", Row::hasContextMark)
                .withProperty("title", Row::title).withProperty("detail", Row::context)
                .withProperty("value", Row::currentValue).withProperty("description", Row::barDescription)
                .withProperty("tone", Row::toneName).withProperty("fill", Row::currentPercent)
                .withProperty("threshold", Row::thresholdPercent).withProperty("status", Row::metricValue)
                .withProperty("hasStatus", Row::hasMetric)
                .styleSheet("threshold-breakdown-listing.css").build());
    }
}
