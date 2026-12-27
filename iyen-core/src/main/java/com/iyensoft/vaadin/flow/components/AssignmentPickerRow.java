package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.shared.Registration;

import java.io.Serial;

/**
 * An assignment row displaying an avatar, primary name, secondary role/description,
 * and an optional action link (e.g. "Change").
 *
 * <p>Typically used in forms to show the currently assigned person (account owner,
 * customer success manager, approver, etc.) with a quick-change affordance.</p>
 *
 * <h3>Structure</h3>
 * <pre>
 * ┌──────────────────────────────────────────┐
 * │  [MS]  Maria Schmidt          [Change]   │
 * │        Account Executive                 │
 * └──────────────────────────────────────────┘
 * </pre>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * AssignmentPickerRow row = new AssignmentPickerRow("Maria Schmidt", "Account Executive · me");
 * row.setColorIndex(2);          // sets the avatar gradient colour (0–7)
 * row.addActionClickListener(e -> openPersonPickerDialog());
 *
 * // Update after user picks someone:
 * row.setName("Tom Bergmann");
 * row.setDescription("Senior CSM");
 * row.setColorIndex(5);
 * }</pre>
 *
 * <h3>Avatar initials</h3>
 * <p>Initials are automatically derived from the name: up to two words, first letter each.
 * Override with {@link #setInitials(String)} for custom display.</p>
 *
 * <h3>CSS file</h3>
 * {@code META-INF/resources/assignment-picker-row.css} — BEM root: {@code .apr}
 */
@StyleSheet("context://assignment-picker-row.css")
public class AssignmentPickerRow extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // ── BEM class constants ───────────────────────────────────────────────

    private static final String CSS_ROOT       = CssClasses.CLASS_APR;
    private static final String CSS_AVATAR     = CssClasses.CLASS_APR_AVATAR;
    private static final String CSS_INFO       = CssClasses.CLASS_APR_INFO;
    private static final String CSS_NAME       = CssClasses.CLASS_APR_NAME;
    private static final String CSS_DESC       = CssClasses.CLASS_APR_DESC;
    private static final String CSS_ACTION     = CssClasses.CLASS_APR_ACTION;
    private static final String CSS_COLOR_PFX  = CssClasses.CLASS_APR_AVATAR_COLOR;

    /** Number of distinct avatar colour presets defined in the CSS. */
    private static final int COLOR_PRESETS = 8;

    // ── DOM structure ─────────────────────────────────────────────────────

    /**
     * The avatar circle. It carries the initials as its own text: the
     * {@code .apr__avatar} rule already centres and styles that text
     * ({@code inline-flex} + {@code align-items}/{@code justify-content}, font,
     * colour), so an inner {@code Span} would be an unstyled, class-less element
     * that only costs an extra server-side Component, state node and DOM node
     * on every row.
     */
    private final Div  avatar        = new Div();
    private final Span nameSpan     = new Span();
    private final Span descSpan     = new Span();
    private final Span actionSpan   = new Span();

    private int    colorIndex     = 0;
    private String overrideInitials;

    // ── Constructor ───────────────────────────────────────────────────────

    /**
     * Creates an {@code AssignmentPickerRow}.
     *
     * @param name        display name of the assigned person (initials derived automatically)
     * @param description secondary description, e.g. role or department (may be {@code null})
     */
    public AssignmentPickerRow(String name, String description) {
        addClassName(CSS_ROOT);

        // Avatar circle — holds the initials directly as its own text
        avatar.addClassName(CSS_AVATAR);
        avatar.addClassName(CSS_COLOR_PFX + colorIndex);

        // Info block
        nameSpan.addClassName(CSS_NAME);
        descSpan.addClassName(CSS_DESC);
        Div info = new Div(nameSpan, descSpan);
        info.addClassName(CSS_INFO);

        // Action link
        actionSpan.addClassName(CSS_ACTION);
        actionSpan.setText(LocalizationProvider.localize("Change", "apr.action_label"));
        actionSpan.getElement().setAttribute("role", "button").setAttribute("tabindex", "0");
        updateActionAriaLabel();
        actionSpan.getElement().addEventListener("keydown", event ->
                com.vaadin.flow.component.ComponentUtil.fireEvent(actionSpan,
                        new ClickEvent<>(actionSpan, true,
                                0, 0, 0, 0, 1, 0, false, false, false, false)))
                .setFilter("event.target === element && (event.key === 'Enter' || event.key === ' ')")
                .addEventData("event.preventDefault()");
        // Prevent the row's click event from also firing when the action span is clicked
        actionSpan.getElement().addEventListener("click", event -> {}).addEventData("event.stopPropagation()");

        add(avatar, info, actionSpan);
        setName(name);
        setDescription(description);
    }

    /**
     * Creates an {@code AssignmentPickerRow} with a {@link Localizable} name and description.
     *
     * @param name        localizable name
     * @param description localizable description (may be {@code null})
     */
    public AssignmentPickerRow(Localizable name, Localizable description) {
        this(
            LocalizationProvider.localize(name.getMessage(), name.getMessageCode()),
            description != null
                ? LocalizationProvider.localize(description.getMessage(), description.getMessageCode())
                : null
        );
    }

    // ── Name ──────────────────────────────────────────────────────────────

    /**
     * Updates the displayed name and re-derives initials (unless overridden via {@link #setInitials}).
     *
     * @param name new name; {@code null} clears the field
     * @return this (fluent)
     */
    public AssignmentPickerRow setName(String name) {
        nameSpan.setText(name != null ? name : "");
        updateActionAriaLabel();
        if (overrideInitials == null) {
            avatar.setText(deriveInitials(name));
        }
        return this;
    }

    // ── Description ───────────────────────────────────────────────────────

    /**
     * Updates the secondary description line (role, department, etc.).
     *
     * @param description new description; {@code null} or empty hides the line
     * @return this (fluent)
     */
    public AssignmentPickerRow setDescription(String description) {
        descSpan.setText(description != null ? description : "");
        descSpan.setVisible(description != null && !description.isEmpty());
        return this;
    }

    // ── Initials ──────────────────────────────────────────────────────────

    /**
     * Overrides the auto-derived initials shown in the avatar circle.
     *
     * @param initials custom initials (1–3 characters recommended); {@code null} restores auto-derivation
     * @return this (fluent)
     */
    public AssignmentPickerRow setInitials(String initials) {
        this.overrideInitials = initials;
        avatar.setText(initials != null ? initials : deriveInitials(nameSpan.getText()));
        return this;
    }

    // ── Avatar colour ─────────────────────────────────────────────────────

    /**
     * Sets the avatar background colour using one of the pre-defined CSS presets (0–7).
     *
     * <p>Each index maps to a distinct gradient in the CSS.  The default is {@code 0} (blue).
     * A consistent index can be derived from a person's ID via {@code id % 8}.</p>
     *
     * @param index colour index in range [0, {@value #COLOR_PRESETS})
     * @return this (fluent)
     */
    public AssignmentPickerRow setColorIndex(int index) {
        // The avatar is held as a field, so no child lookup is needed.
        avatar.removeClassName(CSS_COLOR_PFX + colorIndex);
        this.colorIndex = Math.abs(index) % COLOR_PRESETS;
        avatar.addClassName(CSS_COLOR_PFX + colorIndex);
        return this;
    }

    // ── Action label ──────────────────────────────────────────────────────

    /**
     * Overrides the action link label (default: "Change").
     *
     * @param label new action label; {@code null} hides the action link
     * @return this (fluent)
     */
    public AssignmentPickerRow setActionLabel(String label) {
        actionSpan.setText(label != null ? label : "");
        actionSpan.setVisible(label != null && !label.isEmpty());
        updateActionAriaLabel();
        return this;
    }

    /**
     * Hides the action link entirely.
     *
     * @return this (fluent)
     */
    public AssignmentPickerRow hideAction() {
        actionSpan.setVisible(false);
        return this;
    }

    // ── Action click listener ─────────────────────────────────────────────

    /**
     * Registers a listener called when the action link (e.g. "Change") is clicked.
     *
     * <p>The action click does <em>not</em> propagate to the row's own click listeners.</p>
     *
     * @param listener the listener to register
     * @return a {@link Registration} to remove the listener later
     */
    public Registration addActionClickListener(ComponentEventListener<ClickEvent<Span>> listener) {
        return actionSpan.addClickListener(listener);
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private void updateActionAriaLabel() {
        actionSpan.getElement().setAttribute("aria-label", LocalizationProvider.localize(
                "{0} assignment for {1}", "apr.action_aria", actionSpan.getText(), nameSpan.getText()));
    }

    /**
     * Derives up to two initials from a full name string.
     *
     * <p>Examples: {@code "Maria Schmidt"} → {@code "MS"}, {@code "Tom"} → {@code "T"},
     * {@code null} or blank → {@code "?"}.</p>
     *
     * @param name the full name to derive initials from
     * @return the derived initials string
     */
    public static String deriveInitials(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase();
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }
}
