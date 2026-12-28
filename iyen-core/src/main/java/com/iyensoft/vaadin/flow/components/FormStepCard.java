package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.FormStepCardBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Span;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

/**
 * A form step card — a styled {@link Panel} that represents one step in a multi-step form.
 *
 * <p>Each card shows a numbered (or check-marked) badge, a heading, an optional subtitle, a
 * "STEP N OF M" counter, step content, and an optional help-text footer. Three visual states
 * communicate the step's progress to the user.</p>
 *
 * <h3>Visual states</h3>
 * <ul>
 *   <li>{@link StepState#PENDING} — grey badge, slightly muted card</li>
 *   <li>{@link StepState#CURRENT} — brand-coloured badge with glow ring, highlighted card border</li>
 *   <li>{@link StepState#DONE}    — green badge with a ✓ checkmark</li>
 * </ul>
 *
 * <h3>Usage — via the builder</h3>
 * <pre>{@code
 * FormStepCard card = Components.formStepCard()
 *     .stepNumber(2)
 *     .totalSteps(6)
 *     .title("Primary contact")
 *     .subtitle("Name, email, phone")
 *     .state(FormStepCard.StepState.CURRENT)
 *     .helpText("At least one contact is required before saving.")
 *     .content(nameField, emailField)
 *     .build();
 * }</pre>
 *
 * <h3>CSS file</h3>
 * {@code META-INF/resources/form-step-card.css} — BEM root: {@code .fsc}
 */
@StyleSheet("context://form-step-card.css")
public class FormStepCard extends Panel {

    @Serial
    private static final long serialVersionUID = 1L;

    static final String CSS_ROOT    = CssClasses.CLASS_FSC;
    static final String CSS_PENDING = CssClasses.CLASS_FSC_PENDING;
    static final String CSS_CURRENT = CssClasses.CLASS_FSC_CURRENT;
    static final String CSS_DONE    = CssClasses.CLASS_FSC_DONE;

    private StepState currentState;
    private Span      badge;
    private Span      counter;
    private int       stepNumber;

    /** Constructor — also used directly by {@link com.iyensoft.vaadin.flow.components.builders.FormStepCardBuilder}. */
    public FormStepCard() {
        addClassName(CSS_ROOT);
    }

    /**
     * Visual state of a form step card.
     */
    public enum StepState {

        /** Not yet reached — grey badge, muted appearance. */
        PENDING,

        /** Currently active step — brand badge with glow, highlighted border. */
        CURRENT,

        /** Completed step — green badge with a ✓ checkmark. */
        DONE
    }

    /**
     * Returns the current visual state.
     *
     * @return the current {@link StepState}; may be {@code null} before {@link FormStepCardBuilder#build()} sets it
     */
    public StepState getState() {
        return currentState;
    }

    /** Called by builders to hand off the badge span after DOM assembly. */
    public void initBadge(Span badge, int stepNumber) {
        initStepMeta(badge, null, stepNumber);
    }

    /**
     * Called by builders to hand off the badge and "STEP N OF M" counter spans after DOM assembly.
     *
     * @param badge      the numbered/check-marked badge span
     * @param counter    the "STEP N OF M" counter span; may be {@code null}
     * @param stepNumber the initial step number
     */
    public void initStepMeta(Span badge, Span counter, int stepNumber) {
        this.badge      = badge;
        this.counter    = counter;
        this.stepNumber = stepNumber;
    }

    /**
     * Updates the step number and total-step count shown in the badge and the
     * "STEP N OF M" counter, without rebuilding the card.
     *
     * <p>Called automatically by {@link EntityCreationForm} whenever its step list
     * changes (initial {@code .steps(...)} / {@code .step(...)} build-time calls, and
     * runtime {@link EntityCreationForm#addStep(FormStepCard)} calls), so callers normally
     * no longer need to pass {@code stepNumber}/{@code totalSteps} explicitly to
     * {@link com.iyensoft.vaadin.flow.components.builders.FormStepCardBuilder} — the values
     * set there only matter if the card is used standalone, outside an {@link EntityCreationForm}.</p>
     *
     * @param stepNumber 1-based position of this step among its siblings
     * @param totalSteps total number of steps in the form
     * @return this (fluent)
     */
    public FormStepCard renumber(int stepNumber, int totalSteps) {
        this.stepNumber = stepNumber;
        if (badge != null) {
            badge.setText(currentState == StepState.DONE ? "✓" : String.valueOf(stepNumber));
        }
        if (counter != null) {
            counter.setText(UIUtils.translate("STEP {0} OF {1}", "entity_form.step_counter",
                    String.valueOf(stepNumber), String.valueOf(totalSteps)));
        }
        return this;
    }

    /**
     * Recursively walks this step's content looking for {@link EntityFormPanel} instances,
     * so a caller never has to separately track "which panel belongs to which step" —
     * see {@link FormViewUtils#wireProgressTracking(EntityCreationForm, String, String)} and
     * {@link FormViewUtils#autoWireStepTransitions(EntityCreationForm)}, which use this to
     * auto-discover the panels of every step in a form.
     *
     * @return the {@link EntityFormPanel}s found in this step's content, in DOM order
     *         (empty if the step has no panel content, e.g. a purely informational step)
     */
    public List<EntityFormPanel<?>> findContentPanels() {
        List<EntityFormPanel<?>> result = new ArrayList<>();
        collectPanels(this, result);
        return result;
    }

    private static void collectPanels(Component component, List<EntityFormPanel<?>> out) {
        if (component instanceof EntityFormPanel<?> panel) {
            out.add(panel);
        }
        component.getChildren().forEach(child -> collectPanels(child, out));
    }

    /**
     * Changes the visual state of the card after it has been built.
     *
     * <p>Swaps the BEM modifier CSS class on the root element.
     * Use this to reactively advance the form wizard without rebuilding the card.</p>
     *
     * @param state new state; {@code null} is treated as {@link StepState#PENDING}
     * @return this (fluent)
     */
    public FormStepCard setState(StepState state) {
        if (currentState != null) {
            removeClassName(cssFor(currentState));
        }
        this.currentState = state != null ? state : StepState.PENDING;
        addClassName(cssFor(this.currentState));
        if (badge != null) {
            badge.setText(this.currentState == StepState.DONE ? "✓" : String.valueOf(stepNumber));
        }
        return this;
    }

    // ── Internal helpers ──────────────────────────────────────────────────

    private static String cssFor(StepState state) {
        return switch (state) {
            case PENDING -> CSS_PENDING;
            case CURRENT -> CSS_CURRENT;
            case DONE    -> CSS_DONE;
        };
    }
}
