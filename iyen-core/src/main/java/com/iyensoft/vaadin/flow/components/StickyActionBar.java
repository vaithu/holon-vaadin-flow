package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.io.Serial;

/**
 * A fixed bottom action bar providing persistent action controls with an
 * optional status indicator and an optional completion-progress display.
 *
 * <p>Attach to the page view by adding it as the last child of the view's root layout.
 * On desktop (≥640px viewport) the component uses {@code position: fixed} so it floats
 * above the page content regardless of scroll. On mobile (≤639px) it switches to
 * {@code position: static} and renders as a regular in-flow block at the bottom of
 * whatever container it was added to — it is no longer "sticky" and therefore cannot
 * overlap preceding content, provided it remains the last child added to its parent.
 * It automatically respects the Vaadin AppLayout drawer width via the
 * {@code --vaadin-app-layout-drawer-offset-left} CSS variable, so it will never overlap
 * a {@code SideNav} / drawer sidebar.</p>
 *
 * <p>For an inline (non-sticky) action footer embedded in a form or dialog, use
 * {@link com.iyensoft.vaadin.flow.components.FormFooter} instead.</p>
 *
 * <h3>Structure</h3>
 * <pre>
 * ┌──────────────────────────────────────────────────────────────────────┐
 * │ ● Status text · 8/13 fields  │ Profile 62% ▐░░│ [Btn] [Btn] [Btn] │
 * └──────────────────────────────────────────────────────────────────────┘
 * </pre>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * StickyActionBar bar = Components.stickyActionBar();
 * bar.setStatus("Auto-saved · 2 sec ago · 8/13 fields complete", StickyActionBar.Variant.SUCCESS);
 * bar.setProgress("Profile", 62);
 *
 * bar.addAction(
 *     Components.button().text("Discard").onClick(e -> confirmDiscard()).build(),
 *     Components.button().text("Save customer").primary().onClick(e -> handleSave()).build()
 * );
 *
 * // Optionally override the left offset (default auto-detects AppLayout drawer):
 * bar.setLeftOffset("240px");
 *
 * // Optionally override the bottom offset (default auto-detects AppLayout touch-optimized navbar):
 * bar.setBottomOffset("56px");
 * }</pre>
 *
 * <h3>CSS file</h3>
 * {@code META-INF/resources/sticky-action-bar.css} — BEM root: {@code .sab}
 */
@StyleSheet("context://sticky-action-bar.css")
public class StickyActionBar extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // ── BEM class constants ───────────────────────────────────────────────

    private static final String CSS_ROOT         = CssClasses.CLASS_SAB;
    private static final String CSS_LEFT         = CssClasses.CLASS_SAB_LEFT;
    private static final String CSS_STATUS       = CssClasses.CLASS_SAB_STATUS;
    private static final String CSS_DOT          = CssClasses.CLASS_SAB_DOT;
    private static final String CSS_STATUS_TEXT  = CssClasses.CLASS_SAB_STATUS_TEXT;
    private static final String CSS_PROGRESS     = CssClasses.CLASS_SAB_PROGRESS;
    private static final String CSS_PROG_LABEL   = CssClasses.CLASS_SAB_PROGRESS_LABEL;
    private static final String CSS_PROG_TRACK   = CssClasses.CLASS_SAB_PROGRESS_TRACK;
    private static final String CSS_PROG_FILL    = CssClasses.CLASS_SAB_PROGRESS_FILL;
    private static final String CSS_ACTIONS      = CssClasses.CLASS_SAB_ACTIONS;

    // ── DOM structure ─────────────────────────────────────────────────────

    private Span statusDot;
    private Span statusText;
    private Span progressLabel;
    private Div progressFill;
    private Div statusBlock;
    private Div progressBlock;
    /** Status and progress, attached on first use: a bar of actions only has no left side at all. */
    private Div left;
    private final Div  actionsDiv     = new Div();

    private Variant currentVariant;

    // ── Constructor ───────────────────────────────────────────────────────

    /**
     * Creates an empty {@code StickyActionBar} with no status, no progress, and no actions.
     */
    public StickyActionBar() {
        addClassName(CSS_ROOT);

        // Right side: action buttons
        actionsDiv.addClassName(CSS_ACTIONS);

        add(actionsDiv);
    }

    /** Attaches the left side (status and progress) the first time one of them is used. */
    private void ensureLeft() {
        if (left == null) {
            left = new Div();
            left.addClassName(CSS_LEFT);
            addComponentAsFirst(left);
        }
    }

    private void removeEmptyLeft() {
        if (left != null && left.getChildren().findAny().isEmpty()) {
            remove(left);
            left = null;
        }
    }

    // ── Status ────────────────────────────────────────────────────────────

    /**
     * Updates the status indicator text and dot colour.
     *
     * @param text    status message (e.g. {@code "Auto-saved · 2 sec ago"}); null removes the status
     * @param variant colour variant for the status dot
     * @return this (fluent)
     */
    public StickyActionBar setStatus(String text, Variant variant) {
        if (text == null) {
            if (statusBlock != null) {
                statusBlock.removeFromParent();
                statusBlock = null;
                statusDot = null;
                statusText = null;
                currentVariant = null;
            }
            removeClassName(CssClasses.CLASS_SAB_ERROR);
            removeEmptyLeft();
            return this;
        }
        ensureLeft();
        if (statusBlock == null) {
            statusDot = new Span();
            statusText = new Span();
            statusDot.addClassName(CSS_DOT);
            statusDot.getElement().setAttribute("aria-hidden", "true");
            statusText.addClassName(CSS_STATUS_TEXT);
            statusBlock = new Div(statusDot, statusText);
            statusBlock.addClassName(CSS_STATUS);
            statusBlock.getElement().setAttribute("aria-atomic", "true");
            left.addComponentAsFirst(statusBlock);
        }
        statusText.setText(text != null ? text : "");
        if (currentVariant != null) {
            statusDot.removeClassName(currentVariant.cssClass());
        }
        currentVariant = variant != null ? variant : Variant.SUCCESS;
        statusBlock.getElement().setAttribute("role", currentVariant == Variant.ERROR ? "alert" : "status");
        statusDot.addClassName(currentVariant.cssClass());
        // Reflect error state on the bar root so the background turns red
        if (currentVariant == Variant.ERROR) {
            addClassName(CssClasses.CLASS_SAB_ERROR);
        } else {
            removeClassName(CssClasses.CLASS_SAB_ERROR);
        }
        return this;
    }

    /**
     * Convenience overload using a {@link Localizable} status text.
     *
     * @param text    localizable status message
     * @param variant colour variant for the status dot
     * @return this (fluent)
     */
    public StickyActionBar setStatus(Localizable text, Variant variant) {
        return setStatus(
            LocalizationProvider.localize(text.getMessage(), text.getMessageCode()),
            variant
        );
    }

    // ── Progress ──────────────────────────────────────────────────────────

    /**
     * Shows (or updates) the inline progress indicator.
     *
     * <p>Pass {@code null} label to hide the indicator.</p>
     *
     * @param label   label shown before the bar (e.g. {@code "Profile"}); {@code null} hides the block
     * @param percent completion percentage 0–100 (clamped automatically)
     * @return this (fluent)
     */
    public StickyActionBar setProgress(String label, int percent) {
        if (label == null) {
            return hideProgress();
        }
        int clamped = Math.max(0, Math.min(100, percent));
        ensureLeft();
        if (progressBlock == null) {
            progressLabel = new Span();
            progressFill = new Div();
            Div progressTrack = new Div(progressFill);
            progressTrack.addClassName(CSS_PROG_TRACK);
            progressFill.addClassName(CSS_PROG_FILL);
            progressLabel.addClassName(CSS_PROG_LABEL);
            progressBlock = new Div(progressLabel, progressTrack);
            progressBlock.addClassName(CSS_PROGRESS);
            progressBlock.getElement().setAttribute("role", "progressbar");
            progressBlock.getElement().setAttribute("aria-valuemin", "0");
            progressBlock.getElement().setAttribute("aria-valuemax", "100");
            left.add(progressBlock);
        }
        progressBlock.getElement().setAttribute("aria-label", label);
        progressBlock.getElement().setAttribute("aria-valuenow", Integer.toString(clamped));
        progressLabel.setText(label + " " + clamped + "%");
        progressFill.getElement().getStyle().set("--sab-progress-width", clamped + "%");
        return this;
    }

    /**
     * Hides the progress block.
     *
     * @return this (fluent)
     */
    public StickyActionBar hideProgress() {
        if (progressBlock != null) {
            progressBlock.removeFromParent();
            progressBlock = null;
            progressLabel = null;
            progressFill = null;
        }
        removeEmptyLeft();
        return this;
    }

    // ── Actions ───────────────────────────────────────────────────────────

    /**
     * Appends one or more components (typically {@link com.vaadin.flow.component.button.Button}s)
     * to the action area on the right.
     *
     * <p>Components are displayed in insertion order. Typically add secondary buttons first
     * and the primary action button last.</p>
     *
     * @param components the components to add
     * @return this (fluent)
     */
    public StickyActionBar addAction(Component... components) {
        actionsDiv.add(components);
        return this;
    }

    /**
     * Removes all action components.
     *
     * @return this (fluent)
     */
    public StickyActionBar clearActions() {
        actionsDiv.removeAll();
        return this;
    }

    // ── Left offset ───────────────────────────────────────────────────────

    /**
     * Overrides the {@code left} CSS offset used to avoid overlapping a fixed sidebar.
     *
     * <p>By default the bar automatically uses
     * {@code --vaadin-app-layout-drawer-offset-left} (set by Vaadin's {@code AppLayout})
     * so you usually do <em>not</em> need to call this.  Only use it when the sidebar is
     * not an AppLayout drawer (e.g. a custom fixed panel).</p>
     *
     * @param cssValue any valid CSS length value (e.g. {@code "64px"}, {@code "240px"}, {@code "0"})
     * @return this (fluent)
     */
    public StickyActionBar setLeftOffset(String cssValue) {
        getElement().getStyle().set("--sab-left", cssValue != null ? cssValue : "0");
        return this;
    }

    /**
     * Overrides the {@code bottom} CSS offset used to sit above a fixed bottom navbar.
     *
     * <p>By default the bar automatically uses
     * {@code --vaadin-app-layout-navbar-offset-bottom} (set by Vaadin's {@code AppLayout}
     * when {@code touchOptimized} is {@code true} and the navbar is placed at the bottom).
     * Only call this when using a custom bottom bar that is not an AppLayout navbar.</p>
     *
     * @param cssValue any valid CSS length value (e.g. {@code "56px"}, {@code "3rem"}, {@code "0"})
     * @return this (fluent)
     */
    public StickyActionBar setBottomOffset(String cssValue) {
        getElement().getStyle().set("--sab-bottom", cssValue != null ? cssValue : "0");
        return this;
    }

    // ── Variant ───────────────────────────────────────────────────────────

    /**
     * Semantic colour variant for the status indicator dot.
     */
    public enum Variant {

        /** Green pulsing dot — operation succeeded / data is current. */
        SUCCESS(CssClasses.CLASS_SAB_DOT_SUCCESS),

        /** Amber pulsing dot — operation is in progress. */
        PENDING(CssClasses.CLASS_SAB_DOT_PENDING),

        /** Orange static dot — there are unsaved / unsubmitted changes. */
        WARNING(CssClasses.CLASS_SAB_DOT_WARNING),

        /** Red static dot — an error occurred. */
        ERROR(CssClasses.CLASS_SAB_DOT_ERROR);

        private final String cssClass;

        Variant(String cssClass) {
            this.cssClass = cssClass;
        }

        String cssClass() {
            return cssClass;
        }
    }
}
