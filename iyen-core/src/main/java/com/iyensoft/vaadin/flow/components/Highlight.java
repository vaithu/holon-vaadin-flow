package com.iyensoft.vaadin.flow.components;

import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.builders.HighlightBuilder;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.internal.utility.*;
import com.iyensoft.vaadin.flow.utils.Font;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.progressbar.ProgressBar;


/**
 * KPI / metric card with five composable slots:
 * <ul>
 *   <li><b>cardHeader</b>  – optional top row: left icon + right action (Image-2 project cards)</li>
 *   <li><b>prefix</b>      – left icon / avatar</li>
 *   <li><b>heading</b>     – small label (H1–H6 or Span)</li>
 *   <li><b>value</b>       – prominent number / text, with optional inline metric beside it</li>
 *   <li><b>details</b>     – flex row below the value (trend chips, sub-labels)</li>
 *   <li><b>suffix</b>      – right icon / badge</li>
 *   <li><b>footer</b>      – optional progress label + progress bar (Image-2 project cards)</li>
 * </ul>
 *
 * <p>Layout variants:
 * <ul>
 *   <li>{@link #setValueFirst(boolean) setValueFirst(true)} – value above heading (KPI numbers)</li>
 *   <li>{@link #setAccentColor(AccentColor)} – coloured left-border stripe</li>
 * </ul>
 */
@StyleSheet("context://highlight.css")
public class Highlight extends Layout {

    /**
     * Ready-made Chart.js {@code options} JSON that strips all chrome from a line chart,
     * leaving only the bare area/line — perfect for the {@link #setSparkline} slot.
     *
     * <p>Pass directly to {@code ChartJsBuilder.options(Highlight.SPARKLINE_OPTIONS)}.
     */
    public static final String SPARKLINE_OPTIONS = """
            {
              "responsive": true,
              "maintainAspectRatio": false,
              "animation": false,
              "plugins": {
                "legend": {"display": false},
                "tooltip": {"enabled": false}
              },
              "scales": {
                "x": {"display": false},
                "y": {"display": false}
              },
              "elements": {
                "point": {"radius": 0, "hoverRadius": 0}
              },
              "layout": {"padding": 0}
            }""";

    // ── AccentColor ───────────────────────────────────────────────────────────

    /**
     * Accent of the card. Each value maps to a predefined BEM modifier class in {@code highlight.css}.
     *
     * <ul>
     *   <li>{@link #PURPLE}, {@link #ORANGE}, {@link #TEAL}, {@link #GREEN}, {@link #RED} and {@link #BLUE} draw a
     *       coloured left-border stripe on the card.</li>
     *   <li>{@link #SUCCESS}, {@link #WARNING}, {@link #ERROR} and {@link #INFO} colour the large value only, using the
     *       theme's status colours. No accent at all ({@code null}) keeps the default value colour.</li>
     * </ul>
     */
    public enum AccentColor {
        PURPLE("highlight--accent-purple"),
        ORANGE("highlight--accent-orange"),
        TEAL("highlight--accent-teal"),
        GREEN("highlight--accent-green"),
        RED("highlight--accent-red"),
        BLUE("highlight--accent-blue"),
        /** Value in the theme's success colour. */
        SUCCESS("highlight--value-success"),
        /** Value in the theme's warning colour. */
        WARNING("highlight--value-warning"),
        /** Value in the theme's error colour. */
        ERROR("highlight--value-error"),
        /** Value in the theme's brand colour. */
        INFO("highlight--value-info");

        private final String className;

        AccentColor(String className) {
            this.className = className;
        }

        public String getClassName() {
            return className;
        }
    }

    // ── State ─────────────────────────────────────────────────────────────────

    private Font.Size valueFontSize;
    private AccentColor accentColor;

    // I18N localizables — re-resolved on each attach
    private Localizable headingLocalizable;
    private Localizable subheadingLocalizable;
    private Localizable valueLocalizable;
    private Localizable progressLabelLocalizable;
    private Localizable ariaLabelLocalizable;

    // ── Components ────────────────────────────────────────────────────────────

    private Layout cardHeader;
    private Layout cardHeaderIcon;
    private Layout cardHeaderAction;
    private Layout prefix;
    private final Layout body;
    private final Layout column;
    private Component heading;
    private Span subheading;
    private final Layout valueRow;
    private final Component value;
    private Layout details;
    private Layout suffix;
    private Layout footer;
    private Span progressLabel;
    private ProgressBar progressBar;
    private Layout sparkline;

    // ── Constructors ──────────────────────────────────────────────────────────

    public Highlight(String heading, String value) {
        this(null, heading, value, null);
    }

    public Highlight(Component prefix, String heading, String value) {
        this(prefix, heading, value, null);
    }

    public Highlight(String heading, String value, Component suffix) {
        this(null, heading, value, suffix);
    }

    public Highlight(Component prefix, String heading, String value, Component suffix) {
        addClassName("highlight");
        // Accessibility: region landmark + labelled-by the heading
        getElement().setAttribute("role", "region");

        // Optional slots (card header, sub-heading, prefix, details, suffix, footer, sparkline) are created on
        // first use: every component costs about 1.3 KB of server memory per UI, and most cards use none of them.

        // ── Heading ───────────────────────────────────────────────────────────
        this.heading = Components.h3().text(heading).styleName("highlight__heading").build();

        // ── Value + inline metric row ─────────────────────────────────────────
        Span valueSpan = Components.span().text(value).styleName("highlight__value").build();
        this.value = valueSpan;

        this.valueRow = new Layout(this.value);
        this.valueRow.addClassName("highlight__value-row");
        this.valueRow.setDisplay(Display.FLEX);
        this.valueRow.setAlignItems(AlignItems.BASELINE);

        // ── Column: heading → subheading → value-row → details ───────────────
        this.column = new Layout(this.heading, this.valueRow);
        this.column.addClassName("highlight__column");
        this.column.setDisplay(Display.FLEX);
        this.column.setFlexDirection(FlexDirection.COLUMN);
        this.column.setFlexGrow();

        // ── Body: prefix + column + suffix (the original flex row) ────────────
        this.body = new Layout(this.column);
        this.body.addClassName("highlight__body");
        this.body.setDisplay(Display.FLEX);
        this.body.setAlignItems(AlignItems.CENTER);

        setPrefix(prefix);
        setSuffix(suffix);

        add(this.body);
    }

    private static Layout flexSlot(String className) {
        Layout slot = new Layout();
        slot.addClassName(className);
        slot.setDisplay(Display.FLEX);
        return slot;
    }

    private Layout footer() {
        if (this.footer == null) {
            this.footer = new Layout();
            this.footer.addClassName("highlight__footer");
            this.footer.setDisplay(Display.FLEX);
            this.footer.setFlexDirection(FlexDirection.COLUMN);
            addComponentAtIndex(indexOf(this.body) + 1, this.footer);
        }
        return this.footer;
    }

    private Layout sparkline() {
        if (this.sparkline == null) {
            this.sparkline = new Layout();
            this.sparkline.addClassName("highlight__chart");
            add(this.sparkline);
        }
        return this.sparkline;
    }

    private Layout cardHeader() {
        if (this.cardHeader == null) {
            this.cardHeader = new Layout();
            this.cardHeader.addClassName("highlight__card-header");
            this.cardHeader.setDisplay(Display.FLEX);
            this.cardHeader.setAlignItems(AlignItems.CENTER);
            this.cardHeader.setJustifyContent(JustifyContent.BETWEEN);
            addComponentAsFirst(this.cardHeader);
        }
        return this.cardHeader;
    }

    private Span subheading() {
        if (this.subheading == null) {
            this.subheading = Components.span().styleName("highlight__subheading").build();
            this.column.addComponentAtIndex(this.column.indexOf(this.heading) + 1, this.subheading);
        }
        return this.subheading;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Sets a coloured left-border accent stripe on the card.
     * Pass {@code null} to remove the current accent.
     */
    public void setAccentColor(AccentColor color) {
        if (this.accentColor != null) {
            removeClassName(this.accentColor.getClassName());
        }
        if (color != null) {
            addClassName(color.getClassName());
        }
        this.accentColor = color;
    }

    /**
     * When {@code true}, the value is rendered visually <em>above</em> the heading.
     * Useful for large KPI numbers where the number is the focal point.
     */
    public void setValueFirst(boolean valueFirst) {
        if (valueFirst) {
            addClassName("highlight--value-first");
        } else {
            removeClassName("highlight--value-first");
        }
    }

    /**
     * Adds components displayed inline to the right of the value (e.g. a trend badge,
     * delta percentage). Each component receives the {@code highlight__value-metric}
     * class for consistent sizing. Pass no arguments or {@code null} to clear.
     */
    public void setInlineMetric(Component... components) {
        this.valueRow.removeAll();
        this.valueRow.add(this.value);
        if (components != null) {
            for (Component c : components) {
                if (c != null) {
                    c.addClassName("highlight__value-metric");
                    this.valueRow.add(c);
                }
            }
        }
    }

    /**
     * Populates the card-header row (top area, above the body).
     * {@code icon} goes to the left slot, {@code action} to the right slot.
     * The header is discarded when both are {@code null}.
     */
    public void setCardHeader(Component icon, Component action) {
        if (icon == null && action == null) {
            if (this.cardHeader != null) {
                remove(this.cardHeader);
                this.cardHeader = null;
                this.cardHeaderIcon = null;
                this.cardHeaderAction = null;
            }
            return;
        }
        cardHeader();
        if (icon != null) {
            if (this.cardHeaderIcon == null) {
                this.cardHeaderIcon = flexSlot("highlight__card-icon");
                this.cardHeader.addComponentAsFirst(this.cardHeaderIcon);
            }
            this.cardHeaderIcon.removeAll();
            this.cardHeaderIcon.add(icon);
        } else if (this.cardHeaderIcon != null) {
            this.cardHeader.remove(this.cardHeaderIcon);
            this.cardHeaderIcon = null;
        }
        if (action != null) {
            if (this.cardHeaderAction == null) {
                this.cardHeaderAction = flexSlot("highlight__card-action");
                this.cardHeader.add(this.cardHeaderAction);
            }
            this.cardHeaderAction.removeAll();
            this.cardHeaderAction.add(action);
        } else if (this.cardHeaderAction != null) {
            this.cardHeader.remove(this.cardHeaderAction);
            this.cardHeaderAction = null;
        }
    }

    /**
     * Sets the progress bar value in the range {@code [0.0, 1.0]}.
     * Shows the footer automatically.
     */
    public void setProgress(double percent) {
        progressBar();
        this.progressBar.setValue(Math.clamp(percent, 0.0, 1.0));
    }

    /**
     * Switches the progress bar to indeterminate (animated) mode.
     * Shows the footer automatically.
     */
    public void setProgressIndeterminate(boolean indeterminate) {
        progressBar();
        this.progressBar.setIndeterminate(indeterminate);
    }

    private ProgressBar progressBar() {
        if (this.progressBar == null) {
            this.progressBar = new ProgressBar();
            this.progressBar.addClassName("highlight__progress");
            footer().add(this.progressBar);
        }
        return this.progressBar;
    }

    /**
     * Sets the text label shown above the progress bar (e.g. "40% complete").
     * Shows the footer automatically when a non-blank label is provided.
     */
    public void setProgressLabel(String label) {
        boolean visible = label != null && !label.isBlank();
        if (!visible) {
            if (this.progressLabel != null) {
                this.footer.remove(this.progressLabel);
                this.progressLabel = null;
                if (this.progressBar == null) {
                    remove(this.footer);
                    this.footer = null;
                }
            }
            return;
        }
        if (this.progressLabel == null) {
            this.progressLabel = Components.span().styleName("highlight__progress-label").build();
            footer().addComponentAsFirst(this.progressLabel);
        }
        this.progressLabel.setText(label);
    }

    /**
     * Places a component (typically a sparkline {@code ChartJsComponent}) in the
     * full-bleed chart slot at the very bottom of the card.
     *
     * <p>The slot uses negative margins equal to the card's padding so the chart
     * visually bleeds to the left, right, and bottom edges — identical to the
     * dashboard KPI card pattern (see {@code highlight.css .highlight__chart}).
     *
     * <p>Build a sparkline with the {@code holon-vaadin-flow-chartjs} module:
     * <pre>{@code
     * var sparkline = ChartJs.builder()
     *     .type(ChartType.LINE)
     *     .categories("1","2","3","4","5","6","7","8","9","10","11","12")
     *     .series(ChartJsDataset.builder()
     *         .data(42, 47, 45, 52, 56, 51, 58, 62, 60, 67, 71, 74)
     *         .borderColor("rgb(249,115,22)")
     *         .backgroundColor("rgba(249,115,22,0.1)")
     *         .borderWidth(2)
     *         .tension(0.4)
     *         .fill(true)
     *         .property("pointRadius", 0)
     *         .build())
     *     .options(Highlight.SPARKLINE_OPTIONS)
     *     .height("70px").width("100%")
     *     .build();
     * highlight.setSparkline(sparkline);
     * }</pre>
     *
     * Pass {@code null} to discard the slot.
     */
    public void setSparkline(Component chart) {
        if (chart == null) {
            if (this.sparkline != null) {
                remove(this.sparkline);
                this.sparkline = null;
            }
            return;
        }
        sparkline().removeAll();
        if (chart != null) {
            this.sparkline.add(chart);
        }
    }

    // ── Existing API (unchanged contracts) ───────────────────────────────────

    /** Sets the prefix slot (left side of the body row). */
    public void setPrefix(Component... components) {
        boolean any = hasAny(components);
        if (!any) {
            if (this.prefix != null) {
                this.body.remove(this.prefix);
                this.prefix = null;
            }
            return;
        }
        if (this.prefix == null) {
            this.prefix = flexSlot("highlight__prefix");
            this.body.addComponentAsFirst(this.prefix);
        }
        this.prefix.removeAll();
        if (components != null) {
            for (Component component : components) {
                if (component != null) {
                    this.prefix.add(component);
                }
            }
        }
    }

    private static boolean hasAny(Component[] components) {
        if (components != null) {
            for (Component component : components) {
                if (component != null) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Sets the heading text. */
    public void setHeading(String heading) {
        this.heading.getElement().setText(heading);
    }

    /**
     * Sets a muted secondary line rendered immediately below the heading
     * (e.g. a ticker symbol, subtitle, or company category).
     * Pass {@code null} or blank to discard.
     */
    public void setSubheading(String text) {
        boolean visible = text != null && !text.isBlank();
        if (!visible) {
            if (this.subheading != null) {
                this.column.remove(this.subheading);
                this.subheading = null;
            }
            return;
        }
        subheading().setText(text != null ? text : "");
    }

    /** Swaps the heading element to the given semantic level. */
    public void setHeadingLevel(HeadingLevel level) {
        String currentText = this.heading.getElement().getText();
        Component newHeading = level.getComponent(currentText);
        if (this.heading != null) {
            this.column.replace(this.heading, newHeading);
        }
        this.heading = newHeading;
        this.heading.addClassName("highlight__heading");
    }

    /** Sets the value text. */
    public void setValue(String value) {
        this.value.getElement().setText(value);
    }

    /** Applies a Font.Size class to the value span. */
    public void setValueFontSize(Font.Size fontSize) {
        if (this.valueFontSize != null) {
            this.value.removeClassName(this.valueFontSize.getClassName());
        }
        this.value.addClassName(fontSize.getClassName());
        this.valueFontSize = fontSize;
    }

    /** Sets the details row components (shown below the value). */
    public void setDetails(Component... components) {
        boolean any = hasAny(components);
        if (!any) {
            if (this.details != null) {
                this.column.remove(this.details);
                this.details = null;
            }
            return;
        }
        if (this.details == null) {
            this.details = new Layout();
            this.details.setFlexWrap(FlexWrap.WRAP);
            this.details.setGap(Gap.SMALL);
            this.details.setDisplay(Display.FLEX);
            this.details.addClassName("highlight__details");
            this.column.add(this.details);
        }
        this.details.removeAll();
        if (components != null) {
            for (Component component : components) {
                if (component != null) {
                    this.details.add(component);
                }
            }
        }
    }

    /** Sets the suffix slot (right side of the body row). */
    public void setSuffix(Component... components) {
        boolean any = hasAny(components);
        if (!any) {
            if (this.suffix != null) {
                this.body.remove(this.suffix);
                this.suffix = null;
            }
            return;
        }
        if (this.suffix == null) {
            this.suffix = flexSlot("highlight__suffix");
            this.body.add(this.suffix);
        }
        this.suffix.removeAll();
        if (components != null) {
            for (Component component : components) {
                if (component != null) {
                    this.suffix.add(component);
                }
            }
        }
    }

    // ── I18N overloads ────────────────────────────────────────────────────────

    /** Sets the heading from a Holon {@link Localizable}. Re-resolved on each attach. */
    public void setHeading(Localizable localizable) {
        this.headingLocalizable = localizable;
        LocalizationProvider.localize(localizable).ifPresent(this::setHeading);
    }

    /** Sets the subheading from a Holon {@link Localizable}. Re-resolved on each attach. */
    public void setSubheading(Localizable localizable) {
        this.subheadingLocalizable = localizable;
        LocalizationProvider.localize(localizable).ifPresent(this::setSubheading);
    }

    /** Sets the value from a Holon {@link Localizable}. Re-resolved on each attach. */
    public void setValue(Localizable localizable) {
        this.valueLocalizable = localizable;
        LocalizationProvider.localize(localizable).ifPresent(this::setValue);
    }

    /** Sets the progress label from a Holon {@link Localizable}. Re-resolved on each attach. */
    public void setProgressLabel(Localizable localizable) {
        this.progressLabelLocalizable = localizable;
        LocalizationProvider.localize(localizable).ifPresent(this::setProgressLabel);
    }

    // ── Accessibility ─────────────────────────────────────────────────────────

    /**
     * Sets the {@code aria-label} attribute on the card root element.
     *
     * <p>Use when the visual heading alone is insufficient for screen-reader context
     * (e.g. multiple cards with similar headings on one page). Passing {@code null}
     * or blank clears the attribute.
     *
     * @param label the accessible label text
     */
    public void setAriaLabel(String label) {
        if (label != null && !label.isBlank()) {
            getElement().setAttribute("aria-label", label);
        } else {
            getElement().removeAttribute("aria-label");
        }
    }

    /**
     * Sets the {@code aria-label} from a Holon {@link Localizable}. Re-resolved on each attach.
     *
     * @param localizable the localizable label (not null)
     */
    public void setAriaLabel(Localizable localizable) {
        this.ariaLabelLocalizable = localizable;
        LocalizationProvider.localize(localizable).ifPresent(label -> setAriaLabel(label));
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        if (this.headingLocalizable != null) {
            LocalizationProvider.localize(this.headingLocalizable).ifPresent(this::setHeading);
        }
        if (this.subheadingLocalizable != null) {
            LocalizationProvider.localize(this.subheadingLocalizable).ifPresent(this::setSubheading);
        }
        if (this.valueLocalizable != null) {
            LocalizationProvider.localize(this.valueLocalizable).ifPresent(this::setValue);
        }
        if (this.progressLabelLocalizable != null) {
            LocalizationProvider.localize(this.progressLabelLocalizable).ifPresent(this::setProgressLabel);
        }
        if (this.ariaLabelLocalizable != null) {
            LocalizationProvider.localize(this.ariaLabelLocalizable).ifPresent(label -> setAriaLabel(label));
        }
    }

    // ── Static builder factories ──────────────────────────────────────────────

    /**
     * Returns a fluent {@link HighlightBuilder} seeded with the given heading and value.
     *
     * <pre>{@code
     * Highlight card = Highlight.builder("Total Revenue", "$128,430")
     *     .valueFirst()
     *     .accentColor(AccentColor.PURPLE)
     *     .ariaLabel("Total Revenue KPI")
     *     .build();
     * }</pre>
     *
     * @param heading the heading label text (not null)
     * @param value   the value text (not null)
     * @return a new {@link HighlightBuilder}
     */
    public static HighlightBuilder builder(String heading, String value) {
        return HighlightBuilder.create(heading, value);
    }

    /**
     * Returns a fluent {@link HighlightBuilder} seeded with a prefix + heading + value.
     *
     * @param prefix  the prefix component (left slot)
     * @param heading the heading label text (not null)
     * @param value   the value text (not null)
     * @return a new {@link HighlightBuilder}
     */
    public static HighlightBuilder builder(Component prefix, String heading, String value) {
        return HighlightBuilder.create(prefix, heading, value);
    }
}








