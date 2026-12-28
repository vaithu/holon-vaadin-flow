package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;

import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.builders.EntityCreationFormBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.components.builders.EntityCreationFormConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Focusable;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Static helpers for building common recurring UI patterns inside form views.
 *
 * <p>The {@code .futil__*} CSS classes these helpers apply live in {@code form-utils.css},
 * which is requested automatically for the returned components — no {@code @StyleSheet}
 * declaration is required on the calling view.</p>
 *
 * <p><strong>Notifications:</strong> use {@code Components.notification()} —
 * notifications are not duplicated here.</p>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * // Label above a component (ChipGroup, AssignmentPickerRow, etc.)
 * Div fieldWrapper = FormViewUtils.labeledField("Role", buildRoleChipGroup());
 *
 * // Toggle row (label + description + switch)
 * Div toggleRow = FormViewUtils.toggleRow("Sync with LinkedIn",
 *                                          "Auto-pull profile updates", true);
 *
 * // Subtitle with a red required-field asterisk
 * Component hint = FormViewUtils.requiredFieldsHint();
 * // → "All required fields are marked with *" (star is red)
 * }</pre>
 */
public final class FormViewUtils {

    private FormViewUtils() {}

    // ── Labeled field ─────────────────────────────────────────────────────

    /**
     * Wraps {@code content} in a flex column with a small muted {@code labelText}
     * label above it — suitable for {@link ChipGroup}, assignment rows, or any
     * component that doesn't have its own built-in label.
     *
     * @param labelText label to show above the content
     * @param content   the component to wrap
     * @return a {@code Div} with BEM class {@code futil__field}
     */
    public static Div labeledField(String labelText, Component content) {
        Span label = new Span(labelText);
        label.addClassName(CssClasses.CLASS_FUTIL_FIELD_LABEL);
        Div wrapper = new Div(label, content);
        wrapper.addClassName(CssClasses.CLASS_FUTIL_FIELD);
        StyleSheetSupport.require(wrapper, "form-utils.css");
        return wrapper;
    }

    // ── Toggle row ────────────────────────────────────────────────────────

    /**
     * Creates a horizontal row containing a two-line label block on the left and
     * a boolean switch on the right — a standard settings-panel toggle pattern.
     *
     * @param label       primary label text
     * @param description secondary description text (shown below the label)
     * @param checked     initial switch state
     * @return a {@code Div} with BEM class {@code futil__toggle-row}
     */
    public static Div toggleRow(String label, String description, boolean checked) {
        Span labelSpan = new Span(label);
        labelSpan.addClassName(CssClasses.CLASS_FUTIL_TOGGLE_LABEL);
        Span subSpan = new Span(description);
        subSpan.addClassName(CssClasses.CLASS_FUTIL_TOGGLE_SUB);
        Div left = new Div(labelSpan, subSpan);
        Div row = new Div(left, Input.switch_().withValue(checked).build().getComponent());
        row.addClassName(CssClasses.CLASS_FUTIL_TOGGLE_ROW);
        StyleSheetSupport.require(row, "form-utils.css");
        return row;
    }

    // ── Required-fields hint ──────────────────────────────────────────────

    /**
     * Returns a composite inline component that renders:
     * <pre>All required fields are marked with <span class="required-marker">*</span></pre>
     *
     * <p>Intended for use as a page subtitle via
     * {@link EntityCreationFormBuilder#subtitle(Component)}.</p>
     *
     * @return a {@code Span} containing the hint text with a red asterisk
     */
    public static Component requiredFieldsHint() {
        return requiredFieldsHint(UIUtils.translate("All required fields are marked with", "entity_form.required_hint"));
    }

    /**
     * Returns a composite inline component that renders {@code prefixText} followed
     * by a red asterisk — e.g. {@code "Fields marked with *"}.
     *
     * @param prefixText text that precedes the asterisk (no trailing space needed)
     * @return a {@code Span} containing the hint text with a red asterisk
     */
    public static Component requiredFieldsHint(String prefixText) {
        Span text = new Span((prefixText != null ? prefixText : "") + " ");
        Span star = new Span("*");
        star.addClassName(CssClasses.CLASS_FUTIL_REQUIRED_STAR);
        Span hint = new Span(text, star);
        StyleSheetSupport.require(hint, "form-utils.css");
        return hint;
    }

    // ── Mirrored header/bar action buttons ────────────────────────────────

    /**
     * Holds the two {@link Button} instances that an {@link EntityCreationForm} always needs
     * for the same logical action — one placed in the page header via
     * {@link EntityCreationFormConfigurator#headerAction}, one in the sticky bar via
     * {@link EntityCreationFormConfigurator#barAction} — and lets both be wired to a single
     * handler in one call instead of two separate {@code addClickListener} calls.
     *
     * @see FormViewUtils#mirroredButton(String, boolean)
     */
    public static final class MirroredButton {

        /** The button instance to pass to {@code .headerAction(...)}. */
        public final Button header;
        /** The button instance to pass to {@code .barAction(...)}. */
        public final Button bar;

        private MirroredButton(Button header, Button bar) {
            this.header = header;
            this.bar = bar;
        }

        /**
         * Registers {@code action} as the click handler for both {@link #header} and {@link #bar}.
         *
         * @param action handler invoked when either button is clicked
         * @return this (fluent)
         */
        public MirroredButton onClick(Runnable action) {
            header.addClickListener(e -> action.run());
            bar.addClickListener(e -> action.run());
            return this;
        }

        /**
         * Binds a keyboard shortcut handled in the browser (it also works while an input has focus and the
         * browser default, such as Ctrl+S "save page", is suppressed). Only the header button listens, so
         * the action fires once.
         *
         * @param key       the key
         * @param modifiers the modifier keys
         * @return this (fluent)
         */
        public MirroredButton shortcut(com.vaadin.flow.component.Key key,
                com.vaadin.flow.component.KeyModifier... modifiers) {
            header.addClickShortcut(key, modifiers).setBrowserDefaultAllowed(false);
            blockBrowserDefault(key, modifiers);
            return this;
        }

        private void blockBrowserDefault(com.vaadin.flow.component.Key key,
                com.vaadin.flow.component.KeyModifier... modifiers) {
            var mods = java.util.Arrays.stream(modifiers).map(m -> m.getKeys().get(0))
                    .collect(java.util.stream.Collectors.toSet());
            String k = key.getKeys().get(0).toLowerCase();
            // capture phase on window so the browser's own handling (Ctrl+S "save page") never sees it;
            // the listener is bound to the header button and removed when it detaches
            header.getElement().executeJs("""
                    const k = $0, ctrl = $1, shift = $2, alt = $3;
                    const btn = this;
                    const h = e => {
                      if (!btn.isConnected) {
                        window.removeEventListener('keydown', h, true);
                        return;
                      }
                      if (e.key.toLowerCase() === k && e.ctrlKey === ctrl && e.shiftKey === shift && e.altKey === alt) {
                        e.preventDefault();
                      }
                    };
                    window.addEventListener('keydown', h, true);
                    """, k, mods.contains("Control"), mods.contains("Shift"), mods.contains("Alt"));
        }
    }

    /**
     * Creates a pair of identically labelled {@link Button}s — one for the page header, one for
     * the sticky action bar — avoiding the usual copy-pasted pair of {@code Components.button()...build()}
     * calls plus two {@code addClickListener} registrations that every {@link EntityCreationForm}
     * save/discard action needs.
     *
     * <pre>{@code
     * var send = FormViewUtils.mirroredButton("Send invitation", true)
     *         .onClick(() -> { ... });
     * var discard = FormViewUtils.mirroredButton("Discard", false)
     *         .onClick(this::confirmDiscard);
     *
     * EntityCreationForm form = Components.entityCreationForm()
     *         .headerAction(discard.header, send.header)
     *         .barAction(discard.bar, send.bar)
     *         // ...
     * }</pre>
     *
     * @param text    button label, applied to both buttons
     * @param primary {@code true} to style both buttons as primary
     * @return a {@link MirroredButton} holding the header and bar button instances
     */
    public static MirroredButton mirroredButton(String text, boolean primary) {
        var headerBuilder = Components.button().text(text);
        var barBuilder = Components.button().text(text);
        if (primary) {
            headerBuilder.primary();
            barBuilder.primary();
        }
        return new MirroredButton(headerBuilder.build(), barBuilder.build());
    }

    // ── Progress tracking ─────────────────────────────────────────────────

    /**
     * Recalculates the progress bar and status text for the given {@link EntityCreationForm}
     * based on how many inputs across all {@code panels} are non-blank.
     *
     * @param form          the form whose progress bar and status to update
     * @param panels        all panels whose inputs count toward completion
     * @param progressLabel short label shown next to the progress bar (e.g. {@code "Profile"})
     */
    public static void updateProgress(EntityCreationForm form,
                                      List<EntityFormPanel<?>> panels,
                                      String progressLabel) {
        long total  = panels.stream().flatMap(p -> p.getForm().getElements()).count();
        long filled = panels.stream().flatMap(p -> p.getForm().getElements())
                .filter(input -> {
                    Object v = input.getValue();
                    return v != null && !v.toString().isBlank();
                })
                .count();
        int pct = total > 0 ? (int) (filled * 100 / total) : 0;
        form.setProgress(progressLabel, pct);
        form.setStatus(
                UIUtils.translate("{0}/{1} fields complete", "entity_form.fields_complete", String.valueOf(filled),
                        String.valueOf(total)),
                pct == 100 ? StickyActionBar.Variant.SUCCESS : StickyActionBar.Variant.WARNING);
    }

    /**
     * Attaches a value-change listener to every input inside each panel so that
     * the form's progress bar is updated and the draft badge is shown as dirty
     * whenever any field value changes.
     *
     * @param form            the form to update
     * @param panels          all panels to observe
     * @param progressLabel   short label for the progress bar (e.g. {@code "Profile"})
     * @param dirtyBadgeText  text for the draft badge when the form is dirty
     *                        (e.g. {@code "Unsaved changes"})
     */
    public static void wireProgressTracking(EntityCreationForm form,
                                            List<EntityFormPanel<?>> panels,
                                            String progressLabel,
                                            String dirtyBadgeText) {
        panels.forEach(panel ->
                panel.getForm().getElements().forEach(input ->
                        input.addValueChangeListener(e -> {
                            updateProgress(form, panels, progressLabel);
                            form.setDraftBadge(dirtyBadgeText,
                                    EntityCreationForm.DraftBadgeVariant.WARNING);
                        })));
    }

    /**
     * Recalculates the progress bar and status text for the given {@link EntityCreationForm},
     * auto-discovering the panels to count by walking every {@link FormStepCard} currently
     * in the form (via {@link FormStepCard#findContentPanels()}) — no need to separately
     * track a {@code List<EntityFormPanel<?>>} in the calling view.
     *
     * @param form          the form whose progress bar and status to update
     * @param progressLabel short label shown next to the progress bar (e.g. {@code "Profile"})
     */
    public static void updateProgress(EntityCreationForm form, String progressLabel) {
        updateProgress(form, collectPanels(form), progressLabel);
    }

    /**
     * Attaches a value-change listener to every input of every panel found in the form's steps
     * (see {@link #updateProgress(EntityCreationForm, String)}), so progress and the draft badge
     * stay in sync without the calling view having to assemble its own panel list.
     *
     * @param form            the form to update
     * @param progressLabel   short label for the progress bar (e.g. {@code "Profile"})
     * @param dirtyBadgeText  text for the draft badge when the form is dirty
     *                        (e.g. {@code "Unsaved changes"})
     */
    public static void wireProgressTracking(EntityCreationForm form, String progressLabel, String dirtyBadgeText) {
        wireProgressTracking(form, collectPanels(form), progressLabel, dirtyBadgeText);
    }

    private static List<EntityFormPanel<?>> collectPanels(EntityCreationForm form) {
        return form.getSteps().stream()
                .flatMap(step -> step.findContentPanels().stream())
                .toList();
    }

    // ── Step transitions ──────────────────────────────────────────────────

    /**
     * Wires step-state transitions automatically for every step in {@code form}, in one call:
     * for each {@link FormStepCard}, {@link FormStepCard#findContentPanels()} is used to find
     * its panel(s) — registered via {@link StepTransitionsBuilder#addPanelStep} when found, or
     * via {@link StepTransitionsBuilder#addClickStep} when the step has no panel content (e.g. a
     * purely informational step, or one built from custom components only).
     *
     * <p>Replaces a manual {@code .addPanelStep(step1, panel1).addPanelStep(step2, panel2)...}
     * chain — use {@link #stepTransitions()} directly instead when a step needs
     * {@link StepTransitionsBuilder#autoDone} or deliberately does not track one of its panels.</p>
     *
     * @param form the form whose steps to wire
     * @return a {@link StepTransitionsHandle} for save-time validation
     */
    public static StepTransitionsHandle autoWireStepTransitions(EntityCreationForm form) {
        StepTransitionsBuilder builder = stepTransitions();
        for (FormStepCard step : form.getSteps()) {
            List<EntityFormPanel<?>> panels = step.findContentPanels();
            if (panels.isEmpty()) {
                builder.addClickStep(step);
            } else {
                panels.forEach(panel -> builder.addPanelStep(step, panel));
            }
        }
        return builder.wire();
    }

    /**
     * Returns a new {@link StepTransitionsBuilder} for wiring focus-based step-state
     * transitions (PENDING → CURRENT → DONE) across a multi-step {@link EntityCreationForm}.
     *
     * <pre>{@code
     * StepTransitionsHandle h = FormViewUtils.stepTransitions()
     *         .addPanelStep(step1, orgPanel)
     *         .addPanelStep(step2, contactPanel)
     *         .addClickStep(step5)          // no validation — auto-DONE on leave
     *         .autoDone(step5, step6)        // start in DONE state
     *         .wire();
     *
     * saveBtn.addClickListener(e -> {
     *     if (h.validateAll()) { /* save *\/ } else { /* show errors *\/ }
     * });
     * }</pre>
     */
    public static StepTransitionsBuilder stepTransitions() {
        return new StepTransitionsBuilder();
    }

    /**
     * Handle returned by {@link StepTransitionsBuilder#wire()} that allows callers
     * to trigger a full validation pass (e.g. on Save).
     */
    public interface StepTransitionsHandle {
        /**
         * Validates all panel-backed steps.
         * <ul>
         *   <li>Passing steps → {@link FormStepCard.StepState#DONE}</li>
         *   <li>Failing step that is currently active → {@link FormStepCard.StepState#CURRENT}</li>
         *   <li>Failing step that is not active → {@link FormStepCard.StepState#PENDING}</li>
         * </ul>
         *
         * @return {@code true} if every panel passed validation
         */
        boolean validateAll();
    }

    /**
     * Fluent builder for wiring multi-step form focus transitions.
     * Obtain an instance via {@link FormViewUtils#stepTransitions()}.
     */
    public static final class StepTransitionsBuilder {

        private record StepEntry(FormStepCard step, EntityFormPanel<?> panel) {}

        private final List<StepEntry>    panelSteps    = new ArrayList<>();
        private final List<FormStepCard> clickOnlySteps = new ArrayList<>();
        private final List<FormStepCard> autoDoneSteps  = new ArrayList<>();

        private StepTransitionsBuilder() {}

        /**
         * Registers a step whose completion is determined by validating {@code panel}.
         */
        public StepTransitionsBuilder addPanelStep(FormStepCard step, EntityFormPanel<?> panel) {
            panelSteps.add(new StepEntry(step, panel));
            return this;
        }

        /**
         * Registers a step that has no validation panel — it transitions to DONE
         * automatically when the user leaves it.
         */
        public StepTransitionsBuilder addClickStep(FormStepCard step) {
            clickOnlySteps.add(step);
            return this;
        }

        /**
         * Steps that should immediately be set to {@link FormStepCard.StepState#DONE}
         * after wiring (e.g. steps with no required fields or pre-filled assignments).
         */
        public StepTransitionsBuilder autoDone(FormStepCard... steps) {
            autoDoneSteps.addAll(Arrays.asList(steps));
            return this;
        }

        /**
         * Attaches all focus / click listeners and returns a {@link StepTransitionsHandle}
         * that can be used for save-time validation.
         */
        public StepTransitionsHandle wire() {
            Map<FormStepCard, EntityFormPanel<?>> panelOf = new IdentityHashMap<>();
            panelSteps.forEach(e -> panelOf.put(e.step(), e.panel()));

            AtomicReference<FormStepCard> activeStep = new AtomicReference<>();

            Consumer<FormStepCard> onLeave = leaving -> {
                EntityFormPanel<?> p = panelOf.get(leaving);
                if (p == null) {
                    leaving.setState(FormStepCard.StepState.DONE);
                } else if (p.validate()) {
                    leaving.setState(FormStepCard.StepState.DONE);
                } else {
                    leaving.setState(FormStepCard.StepState.PENDING);
                }
            };

            // Panel steps — wire focus events
            panelSteps.forEach(entry ->
                    entry.panel().getForm().getElements().forEach(input -> {
                        if (input.getComponent() instanceof Focusable<?> focusable) {
                            focusable.addFocusListener(e -> {
                                FormStepCard prev = activeStep.getAndSet(entry.step());
                                if (entry.step().getState() != FormStepCard.StepState.CURRENT) {
                                    entry.step().setState(FormStepCard.StepState.CURRENT);
                                }
                                if (prev != null && prev != entry.step()) {
                                    onLeave.accept(prev);
                                }
                            });
                        }
                    }));

            // Click-only steps — any click activates the step; leaving advances to DONE
            clickOnlySteps.forEach(step ->
                    step.getElement().addEventListener("click", ignored -> {
                        FormStepCard prev = activeStep.getAndSet(step);
                        if (step.getState() != FormStepCard.StepState.CURRENT) {
                            step.setState(FormStepCard.StepState.CURRENT);
                        }
                        if (prev != null && prev != step) {
                            onLeave.accept(prev);
                        }
                    }));

            autoDoneSteps.forEach(step -> step.setState(FormStepCard.StepState.DONE));

            List<StepEntry> capturedSteps = List.copyOf(panelSteps);
            return () -> {
                FormStepCard active = activeStep.get();
                boolean allValid = true;
                boolean focused = false;
                for (StepEntry entry : capturedSteps) {
                    if (!entry.panel().validate(!focused)) {
                        focused = true;
                        allValid = false;
                        entry.step().setState(
                                entry.step() == active
                                        ? FormStepCard.StepState.CURRENT
                                        : FormStepCard.StepState.PENDING);
                    }
                }
                return allValid;
            };
        }
    }
}
