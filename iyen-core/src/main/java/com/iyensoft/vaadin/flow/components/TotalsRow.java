/*
 * Copyright 2016-2024 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.html.Div;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import com.vaadin.flow.component.dependency.StyleSheet;

/**
 * A single label/value row of a {@link TotalsCard}.
 *
 * <p>Composition:
 * <pre>
 * TotalsRow
 *  ├── TotalsLabel ({@link #setLabel(String)} / {@link #setLabel(Localizable)})
 *  └── TotalsValue ({@link #setValue(String)} / {@link #setValue(Localizable)})
 * </pre>
 */
@StyleSheet("context://totals-card.css")
public class TotalsRow extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // -----------------------------------------------------------------------
    // Variant
    // -----------------------------------------------------------------------

    /**
     * Visual variant of a {@link TotalsRow}.
     *
     * <p>When a row is created via the plain {@link TotalsRow#TotalsRow(String, String)} convenience
     * constructor (i.e. no variant is explicitly requested), the variant is automatically inferred
     * from the leading character(s) of the value text:
     * <ul>
     * <li>a leading {@code -} (hyphen-minus) or {@code −} (Unicode minus sign), or a value fully
     * wrapped in accounting-style parentheses (e.g. {@code "(€1,240)"}) &rarr; {@link #NEGATIVE}</li>
     * <li>a leading {@code +} &rarr; {@link #POSITIVE}</li>
     * <li>anything else &rarr; {@link #DEFAULT}</li>
     * </ul>
     * Explicitly passing a variant (including {@link #DEFAULT}) always takes precedence and disables
     * this auto-detection.
     */
    public enum Variant {

        /**
         * Neutral row, no particular emphasis.
         */
        DEFAULT(CssClasses.CLASS_DEFAULT, null),
        /**
         * A row representing a discount / deduction; the value is rendered in the success colour.
         */
        DISCOUNT(CssClasses.CLASS_DISCOUNT, Highlight.AccentColor.SUCCESS),
        /**
         * A row that requires attention (e.g. an open balance); the value is rendered in the warning colour.
         */
        WARNING(CssClasses.CLASS_WARNING, Highlight.AccentColor.WARNING),
        /**
         * A row representing an explicit gain, credit or otherwise favourable amount; the value is
         * rendered in the success colour. Also applied automatically (see {@link Variant}) when a
         * plain-string value starts with {@code +}.
         */
        POSITIVE(CssClasses.CLASS_POSITIVE, Highlight.AccentColor.SUCCESS),
        /**
         * A row representing a loss, overage or otherwise unfavourable amount; the value is rendered
         * in the danger/red colour. Also applied automatically (see {@link Variant}) when a
         * plain-string value is negative (leading {@code -} / {@code −}, or wrapped in parentheses).
         */
        NEGATIVE(CssClasses.CLASS_NEGATIVE, Highlight.AccentColor.ERROR),
        /**
         * A secondary, informational / de-emphasised row (e.g. a recurring fee annotation); both the
         * label and the value are rendered in the muted colour.
         */
        MUTED(CssClasses.CLASS_MUTED, null),
        /**
         * The final, emphasised grand-total row: bold, larger font, top border and accent value colour.
         */
        GRAND_TOTAL(CssClasses.CLASS_GRAND, Highlight.AccentColor.INFO),
        /**
         * A tax row (e.g. VAT); only the value is rendered in the muted colour, the label is unchanged.
         */
        TAX(CssClasses.CLASS_TAX, null),
        /**
         * An amount already received / paid; the whole row is rendered in the success colour.
         */
        PAID(CssClasses.CLASS_PAID, Highlight.AccentColor.SUCCESS),
        /**
         * The outstanding balance due; rendered in the danger colour with a dashed top separator.
         */
        DUE(CssClasses.CLASS_DUE, Highlight.AccentColor.ERROR);

        private final String cssModifier;
        private final Highlight.AccentColor accent;

        Variant(String cssModifier, Highlight.AccentColor accent) {
            this.cssModifier = cssModifier;
            this.accent = accent;
        }

        /**
         * Returns the accent the value is shown in when the row sets none of its own.
         *
         * @return the default accent, {@code null} for a neutral value
         */
        public Highlight.AccentColor getAccent() {
            return accent;
        }

        /**
         * Returns the CSS BEM modifier class associated with this variant.
         *
         * @return the modifier class name (never null)
         */
        public String getCssClass() {
            return CssClasses.CLASS_TOTALS_CARD_ROW_PREFIX + cssModifier;
        }
    }

    // -----------------------------------------------------------------------
    // Internal state
    // -----------------------------------------------------------------------

    private TotalsLabel currentLabel;
    private TotalsValue currentValue;
    private Variant currentVariant;
    private Highlight.AccentColor accent;
    private boolean accentSet;

    private Div breakdown;
    private ClientButton toggle;
    private Span showSpan;
    private Span hideSpan;
    private boolean expanded;
    private boolean serverSync;
    private String showText = LocalizationProvider.localize("Details", "totals_row.show_details");
    private String hideText = LocalizationProvider.localize("Hide", "totals_row.hide_details");
    private final List<Consumer<Boolean>> expandListeners = new ArrayList<>();
    private static int breakdownSequence;

    // -----------------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------------

    /**
     * Creates a row from plain strings, automatically inferring the visual variant from the value's
     * leading sign (see {@link Variant}): a negative-looking value (leading {@code -}/{@code −}, or
     * wrapped in parentheses) is rendered as {@link Variant#NEGATIVE}, a leading {@code +} as
     * {@link Variant#POSITIVE}, otherwise {@link Variant#DEFAULT}.
     *
     * @param label the label text (not null)
     * @param value the value text (not null)
     */
    public TotalsRow(String label, String value) {
        this(new TotalsLabel(label), new TotalsValue(value), detectSignVariant(value));
    }

    /**
     * Creates a row from plain strings with the given variant. Unlike
     * {@link #TotalsRow(String, String)}, the given variant is always honoured as-is, with no
     * automatic sign-based inference.
     *
     * @param label   the label text (not null)
     * @param value   the value text (not null)
     * @param variant the visual variant (not null)
     */
    public TotalsRow(String label, String value, Variant variant) {
        this(new TotalsLabel(label), new TotalsValue(value), variant);
    }

    /**
     * Creates a row from Holon {@link Localizable} messages with the given variant.
     *
     * @param label   the localizable label (not null)
     * @param value   the localizable value (not null)
     * @param variant the visual variant (not null)
     */
    public TotalsRow(Localizable label, Localizable value, Variant variant) {
        this(new TotalsLabel(label), new TotalsValue(value), variant);
    }

    /**
     * Creates a row from pre-built label/value components with the given variant.
     *
     * @param label   the label component (not null)
     * @param value   the value component (not null)
     * @param variant the visual variant (not null)
     */
    public TotalsRow(TotalsLabel label, TotalsValue value, Variant variant) {
        addClassName(CssClasses.CLASS_TOTALS_CARD_ROW);
        add(label, value);
        this.currentLabel = label;
        this.currentValue = value;
        setVariant(variant);
    }

    // -----------------------------------------------------------------------
    // Variant API
    // -----------------------------------------------------------------------

    /**
     * Unicode minus sign, as sometimes used in typeset negative amounts (e.g. {@code "−€142,040"})
     * instead of the plain ASCII hyphen-minus.
     */
    private static final char UNICODE_MINUS_SIGN = '\u2212';

    /**
     * Infers a {@link Variant} from the leading sign of a plain-text value, defaulting to
     * {@link Variant#DEFAULT} when the value is {@code null}, empty, or has no recognisable sign.
     *
     * @param value the value text to inspect
     * @return the inferred {@link Variant} (never null)
     */
    private static Variant detectSignVariant(String value) {
        if (value == null) {
            return Variant.DEFAULT;
        }
        final String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return Variant.DEFAULT;
        }
        // Accounting-style negative notation, e.g. "(€1,240)"
        if (trimmed.length() > 1 && trimmed.charAt(0) == '(' && trimmed.charAt(trimmed.length() - 1) == ')') {
            return Variant.NEGATIVE;
        }
        final char first = trimmed.charAt(0);
        if (first == '-' || first == UNICODE_MINUS_SIGN) {
            return Variant.NEGATIVE;
        }
        if (first == '+') {
            return Variant.POSITIVE;
        }
        return Variant.DEFAULT;
    }

    /**
     * Returns the current visual variant.
     *
     * @return the current {@link Variant} (never null after construction)
     */
    public Variant getVariant() {
        return currentVariant;
    }

    /**
     * Changes the visual variant, swapping the corresponding CSS modifier class.
     *
     * @param variant the new variant (not null)
     */
    public void setVariant(Variant variant) {
        if (this.currentVariant != null) {
            removeClassName(this.currentVariant.getCssClass());
        }
        this.currentVariant = variant;
        if (variant != null) {
            addClassName(variant.getCssClass());
        }
    }

    /**
     * Shows the value in the given accent, the same colour vocabulary as {@link Highlight}: {@code SUCCESS},
     * {@code WARNING}, {@code ERROR}, {@code INFO}, or {@code null} for a neutral value. It overrides the
     * {@linkplain Variant#getAccent() variant's accent}; the variant keeps its layout (weight, borders).
     * The decorative accents ({@code PURPLE}, {@code BLUE}, ...) are shown as {@code INFO}.
     *
     * @param accent the accent, {@code null} for neutral
     * @return this row
     */
    public TotalsRow setAccent(Highlight.AccentColor accent) {
        removeClassName(accentClass());
        this.accent = accent;
        this.accentSet = true;
        addClassName(accentClass());
        return this;
    }

    /** Goes back to the {@linkplain Variant#getAccent() variant's accent}. */
    public void clearAccent() {
        removeClassName(accentClass());
        this.accent = null;
        this.accentSet = false;
    }

    /**
     * Returns the accent the value is shown in: the one set with {@link #setAccent}, otherwise the variant's.
     *
     * @return the accent, {@code null} for a neutral value
     */
    public Highlight.AccentColor getAccent() {
        if (accentSet) {
            return accent;
        }
        return currentVariant != null ? currentVariant.getAccent() : null;
    }

    private String accentClass() {
        if (!accentSet) {
            return CssClasses.CLASS_TOTALS_CARD_ROW_ACCENT_UNSET;
        }
        String name = accent == null ? "neutral" : switch (accent) {
            case SUCCESS -> "success";
            case WARNING -> "warning";
            case ERROR -> "error";
            default -> "info";
        };
        return CssClasses.CLASS_TOTALS_CARD_ROW_ACCENT_PREFIX + name;
    }

    // -----------------------------------------------------------------------
    // Label API
    // -----------------------------------------------------------------------

    /**
     * Returns the current {@link TotalsLabel}.
     *
     * @return the current label component
     */
    public TotalsLabel getLabel() {
        return currentLabel;
    }

    /**
     * Sets (or replaces) the {@link TotalsLabel}.
     *
     * @param label the label component (not null)
     */
    public void setLabel(TotalsLabel label) {
        if (this.currentLabel != null) {
            remove(this.currentLabel);
        }
        this.currentLabel = label;
        addComponentAtIndex(0, label);
    }

    /**
     * Sets the label from a plain string.
     *
     * @param text the label text (not null)
     */
    public void setLabel(String text) {
        setLabel(new TotalsLabel(text));
    }

    /**
     * Sets the label from a Holon {@link Localizable}.
     *
     * @param localizable the localizable message (not null)
     */
    public void setLabel(Localizable localizable) {
        setLabel(new TotalsLabel(localizable));
    }

    // -----------------------------------------------------------------------
    // Value API
    // -----------------------------------------------------------------------

    /**
     * Returns the current {@link TotalsValue}.
     *
     * @return the current value component
     */
    public TotalsValue getValue() {
        return currentValue;
    }

    /**
     * Sets (or replaces) the {@link TotalsValue}.
     *
     * @param value the value component (not null)
     */
    public void setValue(TotalsValue value) {
        if (this.currentValue != null) {
            remove(this.currentValue);
        }
        this.currentValue = value;
        if (breakdown != null) {
            addComponentAtIndex(getElement().indexOfChild(breakdown.getElement()), value);
        } else {
            add(value);
        }
    }

    /**
     * Sets the value from a plain string.
     *
     * @param text the value text (not null)
     */
    public void setValue(String text) {
        setValue(new TotalsValue(text));
    }

    /**
     * Sets the value from a Holon {@link Localizable}.
     *
     * @param localizable the localizable message (not null)
     */
    public void setValue(Localizable localizable) {
        setValue(new TotalsValue(localizable));
    }

    // -----------------------------------------------------------------------
    // Muted value API
    // -----------------------------------------------------------------------

    /**
     * Enables or disables the muted colour style on this row's value (e.g. for an informational,
     * non-monetary-total value such as a recurring fee annotation).
     *
     * @param muted {@code true} to render the value in the muted colour, {@code false} to restore
     *              the variant's default value colour
     */
    public void setValueMuted(boolean muted) {
        if (currentValue != null) {
            currentValue.setMuted(muted);
        }
    }

    // -----------------------------------------------------------------------
    // Breakdown API
    // -----------------------------------------------------------------------

    /**
     * Shows how this row's amount is made up, e.g. a discount split per line. A small toggle after the label shows
     * or hides the rows below it; they are hidden until expanded. An empty or {@code null} list removes the breakdown.
     *
     * @param rows the detail rows, rendered smaller and indented
     */
    public void setBreakdown(List<TotalsRow> rows) {
        if (rows == null || rows.isEmpty()) {
            if (breakdown != null) {
                remove(breakdown, toggle);
                breakdown = null;
                toggle = null;
                showSpan = null;
                hideSpan = null;
                removeClassName(CssClasses.CLASS_TOTALS_CARD_ROW_EXPANDABLE);
            }
            return;
        }
        if (breakdown == null) {
            breakdown = new Div();
            breakdown.addClassName(CssClasses.CLASS_TOTALS_CARD_BREAKDOWN);
            breakdown.setId("totals-breakdown-" + nextBreakdownId());
            // Both labels are in the DOM and CSS shows one by aria-expanded, so the browser can toggle without
            // rewriting text Flow owns.
            showSpan = new Span(showText);
            showSpan.addClassName(CssClasses.CLASS_TOTALS_CARD_TOGGLE_SHOW);
            hideSpan = new Span(hideText);
            hideSpan.addClassName(CssClasses.CLASS_TOTALS_CARD_TOGGLE_HIDE);
            toggle = new ClientButton(showSpan, hideSpan);
            toggle.getThemeNames().addAll(List.of("tertiary-inline", "small"));
            toggle.addClassName(CssClasses.CLASS_TOTALS_CARD_TOGGLE);
            toggle.getElement().setAttribute("aria-controls", breakdown.getId().orElseThrow());
            addComponentAtIndex(getElement().indexOfChild(currentLabel.getElement()) + 1, toggle);
            add(breakdown);
            addClassName(CssClasses.CLASS_TOTALS_CARD_ROW_EXPANDABLE);
            applyExpanded();
            getUI().ifPresent(ui -> installClientToggle());
        }
        breakdown.removeAll();
        rows.forEach(row -> {
            row.addClassName(CssClasses.CLASS_TOTALS_CARD_ROW_DETAIL);
            breakdown.add(row);
        });
    }

    /**
     * Adds one detail row to the breakdown.
     *
     * @param label the detail label
     * @param value the detail value
     * @return the added row
     */
    public TotalsRow addBreakdown(String label, String value) {
        TotalsRow row = new TotalsRow(label, value, Variant.DEFAULT);
        List<TotalsRow> all = new ArrayList<>(getBreakdown());
        all.add(row);
        setBreakdown(all);
        return row;
    }

    /** @return the detail rows, empty when the row has no breakdown */
    public List<TotalsRow> getBreakdown() {
        if (breakdown == null) {
            return Collections.emptyList();
        }
        return breakdown.getChildren().filter(TotalsRow.class::isInstance).map(TotalsRow.class::cast).toList();
    }

    /**
     * @param show the toggle text while the breakdown is hidden (default "Details")
     * @param hide the toggle text while it is shown (default "Hide")
     */
    public void setBreakdownToggleText(String show, String hide) {
        this.showText = show;
        this.hideText = hide;
        if (showSpan != null) {
            showSpan.setText(show);
            hideSpan.setText(hide);
        }
    }

    /**
     * Whether the breakdown is shown, as far as the server knows. The toggle opens and closes the breakdown in the
     * browser without a round trip, so this follows the user's clicks only once an
     * {@link #addExpandListener(Consumer) expand listener} is registered.
     *
     * @return whether the breakdown is shown
     */
    public boolean isExpanded() {
        return expanded;
    }

    /**
     * Shows or hides the breakdown.
     *
     * @param expanded whether the breakdown is shown
     */
    public void setExpanded(boolean expanded) {
        if (this.expanded == expanded) {
            return;
        }
        this.expanded = expanded;
        applyExpanded();
        if (breakdown != null) {
            // The browser may have toggled without telling the server, so the attribute diff alone is not enough.
            getElement().executeJs("""
                    const t = this.querySelector(':scope > .totals-card__toggle');
                    const b = this.querySelector(':scope > .totals-card__breakdown');
                    if (t) {
                      t.setAttribute('aria-expanded', String($0));
                      t.querySelector('.totals-card__toggle-show').hidden = $0;
                      t.querySelector('.totals-card__toggle-hide').hidden = !$0;
                    }
                    if (b) b.hidden = !$0;""", expanded);
        }
        expandListeners.forEach(l -> l.accept(expanded));
    }

    /**
     * Registers a listener for when the breakdown is shown or hidden. The first listener makes every toggle click
     * also notify the server; without one, toggling stays in the browser.
     *
     * @param listener called with the new state when the breakdown is shown or hidden
     */
    public void addExpandListener(Consumer<Boolean> listener) {
        expandListeners.add(listener);
        if (!serverSync) {
            serverSync = true;
            getElement().addEventListener("totals-row-toggle", e -> {
                boolean open = e.getEventData().get("event.detail.expanded").asBoolean();
                if (open != expanded) {
                    expanded = open;
                    applyExpanded();
                    expandListeners.forEach(l -> l.accept(open));
                }
            }).addEventData("event.detail.expanded");
        }
    }

    /** @return the toggle, {@code null} without a breakdown; the browser handles its clicks */
    public Component getBreakdownToggle() {
        return toggle;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        if (breakdown != null) {
            installClientToggle();
        }
    }

    /** Toggles the breakdown in the browser; installed once per client element. */
    private void installClientToggle() {
        getElement().executeJs("""
                if (this.__totalsToggle) return;
                this.__totalsToggle = true;
                this.addEventListener('click', ev => {
                  const t = ev.target.closest('.totals-card__toggle');
                  if (!t || t.parentElement !== this) return;
                  const b = this.querySelector(':scope > .totals-card__breakdown');
                  const open = t.getAttribute('aria-expanded') !== 'true';
                  t.setAttribute('aria-expanded', String(open));
                  t.querySelector('.totals-card__toggle-show').hidden = open;
                  t.querySelector('.totals-card__toggle-hide').hidden = !open;
                  if (b) b.hidden = !open;
                  this.dispatchEvent(new CustomEvent('totals-row-toggle', {detail: {expanded: open}}));
                });""");
    }

    private void applyExpanded() {
        if (breakdown == null) {
            return;
        }
        // An attribute, not setVisible: Flow does not bind the children of an invisible node, so the browser
        // could not show them on its own.
        breakdown.getElement().setAttribute("hidden", !expanded);
        toggle.getElement().setAttribute("aria-expanded", String.valueOf(expanded));
        showSpan.getElement().setAttribute("hidden", expanded);
        hideSpan.getElement().setAttribute("hidden", !expanded);
    }

    private static synchronized int nextBreakdownId() {
        return ++breakdownSequence;
    }
}

