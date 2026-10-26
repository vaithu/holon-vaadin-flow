package com.holonplatform.vaadin.flow.ai.form;

/**
 * How sure the LLM reported being about a single AI-filled field value, modeled after the
 * commercial {@code FormAIController}'s {@code ConfidenceLevel} (Vaadin 25.3+).
 *
 * <p>The model is asked to self-rate every value it writes through
 * {@link BeanPropertyInputFormAIController}'s {@code Form_fillFromText} tool. A value reported
 * without a level (e.g. an older/smaller model that ignores the instruction) is treated as having
 * no confidence information at all — {@link BeanPropertyInputFormAIController#getFieldConfidence(String)}
 * returns empty in that case, which is different from reporting {@link #LOW}.
 */
public enum ConfidenceLevel {

    /** The value is written in the source text/document and was copied as-is. */
    HIGH,

    /**
     * The value follows from the source but needed some interpretation: fields combined, units
     * converted, formats normalized, or one plausible candidate chosen over another.
     */
    MEDIUM,

    /** The source is unclear/ambiguous about this value, or the value is essentially a guess. */
    LOW

}
