package com.holonplatform.vaadin.flow.ai.form;

import tools.jackson.databind.JsonNode;
import com.holonplatform.core.beans.BeanPropertySet;
import com.holonplatform.core.property.Property;
import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.vaadin.flow.ai.datastore.PropertyValues;
import com.holonplatform.vaadin.flow.components.BeanPropertyInputForm;
import com.holonplatform.vaadin.flow.components.Input;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.ai.orchestrator.AIController;
import com.vaadin.flow.component.ai.orchestrator.ResponseListener;
import com.vaadin.flow.component.ai.provider.LLMProvider;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.shared.HasPrefix;
import com.vaadin.flow.component.shared.HasSuffix;
import com.vaadin.flow.component.shared.HasTooltip;
import com.holonplatform.core.Registration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * A Holon-Datastore-first, non-commercial equivalent of Vaadin's commercial {@code FormAIController}
 * for the Holon {@link BeanPropertyInputForm} component.
 *
 * <p>Where the commercial {@code FormAIController} lets the LLM map unstructured/attachment text
 * directly onto arbitrary form fields, this controller exposes a single, tightly-scoped tool
 * ({@code Form_fillFromText}) whose JSON-Schema parameters only allow setting bean properties you
 * explicitly whitelist. Values extracted by the LLM (e.g. from a pasted email, an uploaded receipt
 * or invoice attachment) are converted to the declared property type and written into a fresh bean
 * instance via {@link BeanPropertySet}, then applied with {@link BeanPropertyInputForm#setBean(Object)}
 * — the existing field {@code Validator}s and converters configured on the form still run exactly
 * as if the user had typed the values in by hand; nothing bypasses the form's own validation.
 *
 * <h3>Wiring</h3>
 * <pre>{@code
 * BeanPropertyInputForm<Invoice> form = BeanPropertyInputForm.formLayout(Invoice.class).build();
 *
 * BeanPropertyInputFormAIController<Invoice> formController = BeanPropertyInputFormAIController
 *     .attach(form, Invoice.class, "supplierName", "invoiceNumber", "amount", "dueDate");
 *
 * AIOrchestrator orchestrator = AIOrchestrator.builder(provider,
 *         "Extract invoice fields from the text or attachment the user provides, "
 *       + "then call Form_fillFromText to populate the form. Always let the user review "
 *       + "and confirm before saving.")
 *     .withMessageList(messageList)
 *     .withInput(messageInput)
 *     .withFileReceiver(upload) // enables document attachments (receipts, invoices, ...)
 *     .withController(formController)
 *     .build();
 * }</pre>
 *
 * <p><b>Guardrail:</b> this controller only ever populates the form fields — it never persists
 * data. Saving remains a distinct, explicit user action (e.g. a "Save" button bound to
 * {@link BeanPropertyInputForm#getBean()}), so a hallucinated or malicious extraction can never
 * write to the database without human review.
 *
 * <p><b>Confidence:</b> the LLM is asked to self-rate every value it writes with a
 * {@link ConfidenceLevel} (how sure it is that the value is correct, given the source text or
 * attachment). When reported, the level is kept alongside the field's highlight — exposed via
 * {@link #getFieldConfidence(String)} and shown to the user as a colored indicator/tooltip on the
 * AI-filled field — mirroring the commercial {@code FormAIController}'s confidence-on-field-marker
 * feature (Vaadin 25.3+). A value reported without a level is treated as "unrated", not as "low
 * confidence" — see {@link ConfidenceLevel}.
 *
 * @param <T> the bean type of the target {@link BeanPropertyInputForm}
 */
public final class BeanPropertyInputFormAIController<T> implements AIController {

    private final BeanPropertyInputForm<T> form;
    private final Class<T> beanType;
    private final BeanPropertySet<T> propertySet;
    private final List<String> fillableProperties;
    private final List<Consumer<List<FieldValueChange>>> fieldValueChangeListeners = new CopyOnWriteArrayList<>();
    private final Map<String, ConfidenceLevel> fieldConfidence = new ConcurrentHashMap<>();
    private final Map<ConfidenceLevel, String> confidenceLevelDescriptions = new EnumMap<>(ConfidenceLevel.class);
    private final Map<String, String> fieldReason = new ConcurrentHashMap<>();
    private final Map<String, Object> fieldPreviousValue = java.util.Collections.synchronizedMap(new HashMap<>());
    private final Map<String, Registration> editResetRegistrations = new ConcurrentHashMap<>();

    private static final String AI_HIGHLIGHT_CLASS_NAME = "ai-filled";
    private static final String CONFIDENCE_CLASS_PREFIX = "ai-confidence-";

    private BeanPropertyInputFormAIController(BeanPropertyInputForm<T> form, Class<T> beanType,
            List<String> fillableProperties) {
        this.form = Objects.requireNonNull(form, "form must not be null");
        this.beanType = Objects.requireNonNull(beanType, "beanType must not be null");
        this.propertySet = BeanPropertySet.create(beanType);
        this.fillableProperties = List.copyOf(fillableProperties);
        if (this.fillableProperties.isEmpty()) {
            throw new IllegalArgumentException("At least one fillable property must be whitelisted");
        }
    }

    /**
     * Creates and attaches a new {@link BeanPropertyInputFormAIController}.
     *
     * @param <T>                 bean type
     * @param form                the target form (not null)
     * @param beanType            the form's bean type (not null)
     * @param fillableProperties  the bean property names the LLM is allowed to populate — keep
     *                            this list limited to fields that are safe/expected to be
     *                            filled from unstructured user/document input
     * @return a new controller
     */
    public static <T> BeanPropertyInputFormAIController<T> attach(BeanPropertyInputForm<T> form, Class<T> beanType,
            String... fillableProperties) {
        return new BeanPropertyInputFormAIController<>(form, beanType, List.of(fillableProperties));
    }

    @Override
    public List<LLMProvider.ToolSpec> getTools() {
        return List.of(new LLMProvider.ToolSpec() {

            @Override
            public String getName() {
                return "Form_fillFromText";
            }

            @Override
            public String getDescription() {
                return "Fills the form from extracted field values. Only the following fields may be "
                        + "set: " + String.join(", ", fillableProperties) + ". "
                        + "Do not guess values that are not clearly present in the source text/attachment. "
                        + "For each field, also report a 'confidence' rating of how sure you are the value "
                        + "is correct: " + confidenceLevelInstructions() + " "
                        + "Omit 'confidence' only if you are unable to judge it at all. "
                        + "Also report a short 'reason' (a few words, e.g. quoting or paraphrasing the "
                        + "exact source snippet the value came from) so the user can see why you filled it.";
            }

            @Override
            public String getParametersSchema() {
                String propertyEnum = fillableProperties.stream()
                        .map(p -> "\"" + p + "\"").collect(Collectors.joining(","));
                return """
                        { "type": "object",
                          "properties": {
                            "fields": { "type": "array", "items": { "type": "object",
                              "properties": {
                                "property": { "type": "string", "enum": [%s] },
                                "value": {},
                                "confidence": { "type": "string", "enum": ["HIGH","MEDIUM","LOW"] },
                                "reason": { "type": "string" }
                              }, "required": ["property","value"] } }
                          },
                          "required": ["fields"] }""".formatted(propertyEnum);
            }

            @Override
            public String execute(JsonNode arguments) {
                return fillForm(arguments);
            }
        });
    }

    @Override
    public void onResponse(ResponseListener.ResponseEvent event) {
        // No per-turn state retained.
    }

    private String fillForm(JsonNode arguments) {
        if (!arguments.hasNonNull("fields") || arguments.get("fields").isEmpty()) {
            throw new IllegalArgumentException("At least one field is required");
        }

        PropertyBox.Builder boxBuilder = PropertyBox.builder(propertySet);
        List<String> appliedProperties = new ArrayList<>();
        Map<String, ConfidenceLevel> reportedConfidence = new HashMap<>();
        Map<String, String> reportedReason = new HashMap<>();
        for (JsonNode field : arguments.get("fields")) {
            String name = field.get("property").asString();
            if (!fillableProperties.contains(name)) {
                throw new IllegalArgumentException("Property [" + name + "] is not allowed to be AI-filled");
            }
            Property<?> property = propertySet.property(name);
            @SuppressWarnings("unchecked")
            Property<Object> objectProperty = (Property<Object>) property;
            boxBuilder.set(objectProperty, PropertyValues.convert(property, field.get("value")));
            appliedProperties.add(name);
            if (field.hasNonNull("confidence")) {
                try {
                    reportedConfidence.put(name, ConfidenceLevel.valueOf(field.get("confidence").asString()));
                } catch (IllegalArgumentException invalidLevel) {
                    // A malformed/unknown confidence level is dropped — never blocks the fill.
                }
            }
            if (field.hasNonNull("reason")) {
                reportedReason.put(name, field.get("reason").asString());
            }
        }
        PropertyBox box = boxBuilder.build();

        // Tool calls are invoked by the LLM provider on its own (reactive/background) thread,
        // not on the Vaadin UI thread that started the conversation turn — so any read/write
        // of the form's UI components must go through UI#access(...) to acquire the session
        // lock, exactly as if this were a push-driven background update.
        applyOnUiThread(() -> {
            T previousBean = form.getBean();

            T filled;
            try {
                T instance = beanType.getDeclaredConstructor().newInstance();
                filled = propertySet.write(box, instance);
                form.setBean(filled);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Could not instantiate [" + beanType.getName()
                        + "] — a public no-args constructor is required", e);
            }

            List<FieldValueChange> changes = new ArrayList<>();
            for (String name : appliedProperties) {
                Object oldValue = previousBean != null ? propertySet.read(name, previousBean) : null;
                Object newValue = propertySet.read(name, filled);
                if (!Objects.equals(oldValue, newValue)) {
                    ConfidenceLevel confidence = reportedConfidence.get(name);
                    if (confidence != null) {
                        fieldConfidence.put(name, confidence);
                    } else {
                        fieldConfidence.remove(name);
                    }
                    String reason = reportedReason.get(name);
                    if (reason != null) {
                        fieldReason.put(name, reason);
                    } else {
                        fieldReason.remove(name);
                    }
                    fieldPreviousValue.put(name, oldValue);
                    changes.add(new FieldValueChange(name, oldValue, newValue, Optional.ofNullable(confidence)));
                    showHighlight(name, confidence);
                }
            }
            if (!changes.isEmpty()) {
                fieldValueChangeListeners.forEach(listener -> listener.accept(changes));
                focusLowestConfidenceField(changes);
            }
        });

        return "Form pre-filled with " + appliedProperties.size() + " field(s). Please review before saving.";
    }

    /**
     * After a fill, draws the user's attention to whichever newly-filled field is least likely to
     * be correct: the one with the lowest self-reported {@link ConfidenceLevel} (ties broken by
     * field order), or — if none of the changed fields reported a confidence level at all — no
     * focus change is made, since "unrated" isn't necessarily "risky".
     *
     * @param changes the fields that were just changed by this fill
     */
    private void focusLowestConfidenceField(List<FieldValueChange> changes) {
        changes.stream()
                .filter(change -> change.confidence().isPresent())
                .max(Comparator.comparingInt(change -> change.confidence().get().ordinal()))
                .map(FieldValueChange::property)
                .flatMap(property -> form.getInput(objectProperty(property)))
                .ifPresent(Input::focus);
    }

    /**
     * Runs {@code action} with the Vaadin session lock held, whether this is called from the UI
     * thread that already holds it (runs immediately, e.g. when the LLM provider happens to
     * invoke tools synchronously) or from an unrelated background thread (the common case for
     * reactive LLM providers), in which case it is dispatched via {@link UI#access(Command)} and
     * awaited so the tool's return value only reaches the model once the form has actually been
     * updated.
     *
     * @param action the UI-mutating action to run
     */
    private void applyOnUiThread(Runnable action) {
        var ui = form.getComponent().getUI().orElse(null);
        if (ui == null || ui.getSession() == null) {
            // Not attached to a UI (e.g. in a unit test): just run inline.
            action.run();
            return;
        }
        try {
            ui.access(action::run).get();
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new IllegalStateException("Failed to apply AI-filled values to the form", cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while applying AI-filled values to the form", e);
        }
    }

    // ------------------------------------------------------------------ //
    // Field highlighting & change notification — a dependency-free equivalent
    // of the commercial FormAIController's vaadin-field-highlighter-based
    // showHighlight()/hideHighlight()/addFieldValueChangedListener() API.
    // ------------------------------------------------------------------ //

    /**
     * A single AI-driven field change, reported to {@link #addFieldValueChangedListener(Consumer)}
     * listeners right after {@code Form_fillFromText} is applied.
     *
     * @param property   the bean property name that changed
     * @param oldValue   the value before the AI fill (may be {@code null})
     * @param newValue   the value after the AI fill
     * @param confidence the confidence level the LLM self-reported for this value, or
     *                   {@link Optional#empty()} when the model didn't rate it
     */
    public record FieldValueChange(String property, Object oldValue, Object newValue,
            Optional<ConfidenceLevel> confidence) {
    }

    /**
     * Registers a listener invoked with the list of fields the LLM actually changed, right after
     * each successful {@code Form_fillFromText} tool call — e.g. to log which fields were
     * AI-populated, or to drive a custom highlight/audit UI.
     *
     * @param listener the listener to register (not null)
     */
    public void addFieldValueChangedListener(Consumer<List<FieldValueChange>> listener) {
        fieldValueChangeListeners.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    /**
     * Replaces the built-in wording used, in the tool description sent to the LLM, to explain what
     * a given {@link ConfidenceLevel} means — mirroring the commercial {@code FormAIController}'s
     * {@code describeConfidenceLevel()}. Call this before attaching the orchestrator so the custom
     * wording is in effect from the first turn.
     *
     * @param level       the confidence level to redefine
     * @param description the replacement meaning, written as the model should read it
     *                     (e.g. {@code "the value follows from the document but was reformatted"})
     */
    public void describeConfidenceLevel(ConfidenceLevel level, String description) {
        confidenceLevelDescriptions.put(Objects.requireNonNull(level, "level must not be null"),
                Objects.requireNonNull(description, "description must not be null"));
    }

    /**
     * Returns the confidence level the LLM self-reported for the given property's current value,
     * if any. Cleared automatically once the field's value no longer matches what the AI wrote
     * (e.g. the user edited it, or {@link #hideHighlight(String)} is called).
     *
     * @param property the bean property name
     * @return the reported confidence level, or {@link Optional#empty()} if the value was never
     *         AI-filled or was filled without a reported confidence
     */
    public Optional<ConfidenceLevel> getFieldConfidence(String property) {
        return Optional.ofNullable(fieldConfidence.get(property));
    }

    /**
     * Adds a {@code "ai-filled"} CSS class name to the given property's input component, so it can
     * be visually flagged (e.g. with a themed border/background) as AI-populated. Automatically
     * invoked for every field changed by {@code Form_fillFromText}; call {@link #hideHighlight(String)}
     * once the user has reviewed/edited the field.
     *
     * @param property the bean property name whose input should be highlighted
     */
    public void showHighlight(String property) {
        showHighlight(property, fieldConfidence.get(property));
    }

    private void showHighlight(String property, ConfidenceLevel confidence) {
        form.getInput(objectProperty(property)).ifPresent(input -> {
            Component component = input.getComponent();
            // Remove-then-add (rather than a plain add) so that CSS animations tied to the class
            // (e.g. a "fill pulse" keyframe) retrigger even when the field is re-filled while
            // already highlighted, instead of being a no-op class toggle the browser ignores.
            component.getElement().getClassList().remove(AI_HIGHLIGHT_CLASS_NAME);
            component.getElement().getClassList().add(AI_HIGHLIGHT_CLASS_NAME);
            for (ConfidenceLevel level : ConfidenceLevel.values()) {
                component.getElement().getClassList().remove(CONFIDENCE_CLASS_PREFIX + level.name().toLowerCase());
            }
            StringBuilder tooltip = new StringBuilder("AI-filled");
            if (confidence != null) {
                component.getElement().getClassList().add(CONFIDENCE_CLASS_PREFIX + confidence.name().toLowerCase());
                tooltip.append(" — confidence: ").append(confidence.name());
            }
            String reason = fieldReason.get(property);
            if (reason != null && !reason.isBlank()) {
                tooltip.append(" (").append(reason).append(")");
            }
            if (component instanceof HasTooltip tooltipTarget) {
                tooltipTarget.setTooltipText(tooltip.toString());
            }
            attachRevertControl(property, input, component);
        });
    }

    /**
     * Adds a small revert icon to the field's prefix/suffix slot (whichever the component
     * supports), letting the user restore the pre-AI value for just that field with one click —
     * without clearing the rest of the form. Re-registering is idempotent: any previously attached
     * revert control/listener for the property is replaced.
     */
    private void attachRevertControl(String property, Input<?> input, Component component) {
        Icon revertIcon = VaadinIcon.ROTATE_LEFT.create();
        revertIcon.getElement().getStyle().set("cursor", "pointer");
        revertIcon.getElement().setAttribute("title", "Revert to the value before this AI fill");
        revertIcon.addClickListener(event -> revertField(property));
        if (component instanceof HasSuffix suffixed) {
            suffixed.setSuffixComponent(revertIcon);
        } else if (component instanceof HasPrefix prefixed) {
            prefixed.setPrefixComponent(revertIcon);
        }

        // Edit-resets-confidence: once the user types/picks a new value by hand (not a
        // programmatic rebind from another AI fill), the field is "human-verified" — clear its
        // highlight/confidence/revert control so stale AI state doesn't linger on reviewed data.
        Registration previous = editResetRegistrations.remove(property);
        if (previous != null) {
            previous.remove();
        }
        @SuppressWarnings("unchecked")
        Input<Object> objectInput = (Input<Object>) input;
        Registration registration = objectInput.addValueChangeListener(changeEvent -> {
            if (changeEvent.isUserOriginated()) {
                hideHighlight(property);
            }
        });
        editResetRegistrations.put(property, registration);
    }

    /**
     * Restores the given property's value as it was immediately before the last AI fill that
     * changed it, without touching any other field, and clears the field's highlight/confidence.
     * Does nothing if the property was never AI-filled (or has already been reverted/edited).
     *
     * @param property the bean property name to revert
     */
    public void revertField(String property) {
        if (!fieldPreviousValue.containsKey(property)) {
            return;
        }
        Object previousValue = fieldPreviousValue.get(property);
        form.getInput(objectProperty(property)).ifPresent(input -> {
            @SuppressWarnings("unchecked")
            Input<Object> objectInput = (Input<Object>) input;
            objectInput.setValue(previousValue);
        });
        fieldPreviousValue.remove(property);
        hideHighlight(property);
    }

    /**
     * Returns the short justification the LLM self-reported for the given property's current
     * AI-filled value (e.g. the source snippet it was read from), if any.
     *
     * @param property the bean property name
     * @return the reported reason, or {@link Optional#empty()} if none was reported or the field
     *         wasn't AI-filled
     */
    public Optional<String> getFieldReason(String property) {
        return Optional.ofNullable(fieldReason.get(property));
    }

    /**
     * Removes the {@code "ai-filled"} highlight (and any confidence indicator, revert control and
     * edit-reset listener) previously applied by {@link #showHighlight(String)}.
     *
     * @param property the bean property name whose input should no longer be highlighted
     */
    public void hideHighlight(String property) {
        fieldConfidence.remove(property);
        fieldReason.remove(property);
        Registration registration = editResetRegistrations.remove(property);
        if (registration != null) {
            registration.remove();
        }
        form.getInput(objectProperty(property)).ifPresent(input -> {
            Component component = input.getComponent();
            component.getElement().getClassList().remove(AI_HIGHLIGHT_CLASS_NAME);
            for (ConfidenceLevel level : ConfidenceLevel.values()) {
                component.getElement().getClassList().remove(CONFIDENCE_CLASS_PREFIX + level.name().toLowerCase());
            }
            if (component instanceof HasTooltip tooltipTarget) {
                tooltipTarget.setTooltipText(null);
            }
            if (component instanceof HasSuffix suffixed) {
                suffixed.setSuffixComponent(null);
            } else if (component instanceof HasPrefix prefixed) {
                prefixed.setPrefixComponent(null);
            }
        });
    }

    private String confidenceLevelInstructions() {
        return "HIGH (" + confidenceLevelDescriptions.getOrDefault(ConfidenceLevel.HIGH,
                "the value is written in the source text/document and copied as-is") + "), "
                + "MEDIUM (" + confidenceLevelDescriptions.getOrDefault(ConfidenceLevel.MEDIUM,
                        "the value follows from the source but needed some interpretation: fields "
                                + "combined, units converted, or one candidate chosen over another")
                + "), "
                + "LOW (" + confidenceLevelDescriptions.getOrDefault(ConfidenceLevel.LOW,
                        "the source is unclear, or the value is a guess") + ").";
    }

    @SuppressWarnings("unchecked")
    private Property<Object> objectProperty(String name) {
        return (Property<Object>) propertySet.property(name);
    }

}

