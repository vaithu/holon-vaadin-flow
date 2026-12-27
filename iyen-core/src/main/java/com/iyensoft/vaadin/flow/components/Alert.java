package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.builders.AlertBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;

import java.io.Serial;

/**
 * Contextual alert component inspired by shadcn/ui Alert.
 *
 * <p>Composition:
 * <pre>
 * Alert
 *  ├── Icon            (optional — {@link #setIcon(Component)})
 *  ├── AlertTitle      ({@link #setTitle(AlertTitle)} / {@link #setTitle(String)} / {@link #setTitle(Localizable)})
 *  ├── AlertDescription({@link #setDescription(AlertDescription)} / {@link #setDescription(String)})
 *  └── AlertAction     ({@link #setAction(AlertAction)} / {@link #setAction(Component...)})
 * </pre>
 *
 * <p>Preferred usage via builder:
 * <pre>{@code
 * Alert alert = Alert.builder(Alert.Variant.DESTRUCTIVE)
 *     .icon(LucideIcon.TRIANGLE_ALERT.create())
 *     .title(Localizable.builder()
 *             .message("Something went wrong")
 *             .messageCode("alert.title.error")
 *             .build())
 *     .description(Localizable.builder()
 *             .message("Your session expired. Please sign in again.")
 *             .messageCode("alert.desc.session-expired")
 *             .build())
 *     .action(new Button("Sign in"))
 *     .build();
 * }</pre>
 *
 * <p>All visual styling is handled by {@code alert.css}; no inline styles or theme tokens are used.
 * Variant colours are exposed as overridable CSS custom properties (e.g. {@code --alert-default-bg}).
 */
@StyleSheet("context://alert.css")
public class Alert extends Div {

    @Serial
    private static final long serialVersionUID = 1L;

    // -----------------------------------------------------------------------
    // Variant
    // -----------------------------------------------------------------------

    /**
     * Visual variant of the alert.
     */
    public enum Variant {

        DEFAULT(CssClasses.CLASS_DEFAULT),
        DESTRUCTIVE(CssClasses.CLASS_DESTRUCTIVE),
        WARNING(CssClasses.CLASS_WARNING),
        SUCCESS(CssClasses.CLASS_SUCCESS_2),
        INFO(CssClasses.CLASS_INFO);

        private final String cssModifier;

        Variant(String cssModifier) {
            this.cssModifier = cssModifier;
        }

        /**
         * Returns the CSS modifier name for this variant.
         *
         * @return the modifier name (never null)
         */
        public String getCssModifier() {
            return cssModifier;
        }

        /**
         * Returns whether this is the neutral default variant.
         *
         * @return true if this is the default variant
         */
        public boolean isDefault() {
            return this == DEFAULT;
        }

        /**
         * Returns the CSS class name for the given component prefix.
         *
         * @param componentPrefix the component prefix, for example {@code alert}
         *                        or {@code icon-badge}
         * @return the full CSS class name (never null)
         */
        public String getCssClass(String componentPrefix) {
            return getCssClass(componentPrefix, "--");
        }

        /**
         * Returns the CSS class name for the given component prefix and separator.
         *
         * @param componentPrefix the component prefix, for example {@code alert}
         *                        or {@code avatar--badge}
         * @param separator the separator between prefix and modifier, for example
         *                  {@code "--"} or {@code "-"}
         * @return the full CSS class name (never null)
         */
        public String getCssClass(String componentPrefix, String separator) {
            return componentPrefix + separator + cssModifier;
        }

        /**
         * Returns the CSS BEM modifier class associated with this variant.
         *
         * @return the modifier class name (never null)
         */
        public String getCssClass() {
            return getCssClass("alert");
        }
    }

    // -----------------------------------------------------------------------
    // Internal state
    // -----------------------------------------------------------------------

    private final Div iconSlot;
    private final Div titleRow;
    private final Div contentSlot;

    private Variant currentVariant;
    private AlertTitle currentTitle;
    private AlertDescription currentDescription;
    private AlertAction currentAction;

    // -----------------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------------

    /**
     * Creates a {@link Variant#DEFAULT} alert with no content.
     */
    public Alert() {
        this(Variant.DEFAULT);
    }

    /**
     * Creates an alert with the given variant and no content.
     *
     * @param variant the visual variant (not null)
     */
    public Alert(Variant variant) {
        addClassName(CssClasses.CLASS_ALERT);
        getElement().setAttribute("role", "alert");

        this.iconSlot = Components.div().styleName(CssClasses.CLASS_ALERT_ICON).visible(false).build();

        // titleRow groups icon + title so they always appear side-by-side,
        // independent of outer layout or CSS alignment.
        this.titleRow = Components.div().styleName(CssClasses.CLASS_ALERT_TITLE_ROW).build();
        this.titleRow.add(iconSlot);

        this.contentSlot = Components.div().styleName(CssClasses.CLASS_ALERT_CONTENT).build();
        this.contentSlot.add(titleRow);  // titleRow is always index 0

        add(contentSlot);
        setVariant(variant);
    }

    // -----------------------------------------------------------------------
    // Static factory
    // -----------------------------------------------------------------------

    /**
     * Obtain an {@link AlertBuilder} for a {@link Variant#DEFAULT} alert.
     *
     * @return a new {@link AlertBuilder}
     */
    public static AlertBuilder builder() {
        return AlertBuilder.create();
    }

    /**
     * Obtain an {@link AlertBuilder} for the given variant.
     *
     * @param variant the visual variant (not null)
     * @return a new {@link AlertBuilder}
     */
    public static AlertBuilder builder(Variant variant) {
        return AlertBuilder.create(variant);
    }

    // -----------------------------------------------------------------------
    // Variant API
    // -----------------------------------------------------------------------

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

    // -----------------------------------------------------------------------
    // Icon API
    // -----------------------------------------------------------------------

    /**
     * Sets the leading icon. The icon is placed inside the title row so it always
     * appears directly beside the title text. Adds the {@code alert--has-icon}
     * modifier class for any additional icon-specific CSS overrides.
     * Passing {@code null} clears the icon.
     *
     * @param icon the Vaadin icon to display, or {@code null} to clear
     */
    public void setIcon(Component icon) {
        if (icon == null) {
            clearIcon();
            return;
        }
        iconSlot.removeAll();
        iconSlot.add(icon);
        iconSlot.setVisible(true);
        addClassName(CssClasses.CLASS_ALERT_HAS_ICON);
    }

    /**
     * Removes the leading icon and reverts to the single-column layout.
     */
    public void clearIcon() {
        iconSlot.removeAll();
        iconSlot.setVisible(false);
        removeClassName(CssClasses.CLASS_ALERT_HAS_ICON);
    }

    // -----------------------------------------------------------------------
    // Title API
    // -----------------------------------------------------------------------

    /**
     * Returns the current {@link AlertTitle}, or {@code null} if not set.
     *
     * @return the current title component
     */
    public AlertTitle getAlertTitle() {
        return currentTitle;
    }

    /**
     * Sets (or replaces) the {@link AlertTitle}. Passing {@code null} removes it.
     *
     * @param title the title component, or {@code null} to remove
     */
    public void setTitle(AlertTitle title) {
        if (this.currentTitle != null) {
            titleRow.remove(this.currentTitle);
        }
        this.currentTitle = title;
        if (title != null) {
            titleRow.add(title);  // appended after iconSlot inside titleRow
        }
    }

    /**
     * Sets the title from a plain string.
     *
     * @param text the title text (not null)
     */
    public void setTitle(String text) {
        setTitle(new AlertTitle(text));
    }

    /**
     * Sets the title from a Holon {@link Localizable}.
     * The text is resolved on first attach; re-resolved on subsequent attaches.
     *
     * @param localizable the localizable message (not null)
     */
    public void setTitle(Localizable localizable) {
        setTitle(new AlertTitle(localizable));
    }

    // -----------------------------------------------------------------------
    // Description API
    // -----------------------------------------------------------------------

    /**
     * Returns the current {@link AlertDescription}, or {@code null} if not set.
     *
     * @return the current description component
     */
    public AlertDescription getDescription() {
        return currentDescription;
    }

    /**
     * Sets (or replaces) the {@link AlertDescription}. Passing {@code null} removes it.
     *
     * @param description the description component, or {@code null} to remove
     */
    public void setDescription(AlertDescription description) {
        if (this.currentDescription != null) {
            contentSlot.remove(this.currentDescription);
        }
        this.currentDescription = description;
        if (description != null) {
            // titleRow is always at index 0; description always follows it at index 1
            contentSlot.addComponentAtIndex(1, description);
        }
    }

    /**
     * Sets the description from a plain string.
     *
     * @param text the description text (not null)
     */
    public void setDescription(String text) {
        setDescription(new AlertDescription(text));
    }

    /**
     * Sets the description from a Holon {@link Localizable}.
     * The text is resolved on first attach; re-resolved on subsequent attaches.
     *
     * @param localizable the localizable message (not null)
     */
    public void setDescription(Localizable localizable) {
        setDescription(new AlertDescription(localizable));
    }

    // -----------------------------------------------------------------------
    // Action API
    // -----------------------------------------------------------------------

    /**
     * Returns the current {@link AlertAction}, or {@code null} if not set.
     *
     * @return the current action container
     */
    public AlertAction getAction() {
        return currentAction;
    }

    /**
     * Sets (or replaces) the {@link AlertAction}. Passing {@code null} removes it.
     *
     * @param action the action container, or {@code null} to remove
     */
    public void setAction(AlertAction action) {
        if (this.currentAction != null) {
            contentSlot.remove(this.currentAction);
        }
        this.currentAction = action;
        if (action != null) {
            contentSlot.add(action);
        }
    }

    /**
     * Wraps the given components in an {@link AlertAction} and sets it.
     *
     * @param actions action components (buttons, links, etc.)
     */
    public void setAction(Component... actions) {
        setAction(new AlertAction(actions));
    }

    // -----------------------------------------------------------------------
    // Inline-action layout API
    // -----------------------------------------------------------------------

    /**
     * Enables or disables the inline-action layout ({@code alert--inline}).
     *
     * <p>When enabled, the action is placed to the right of the title/description
     * instead of below them. Useful for compact list rows such as stock alert items.</p>
     *
     * @param inline {@code true} to enable the inline layout, {@code false} to restore default
     */
    public void setInlineAction(boolean inline) {
        if (inline) {
            addClassName(CssClasses.CLASS_ALERT_INLINE);
        } else {
            removeClassName(CssClasses.CLASS_ALERT_INLINE);
        }
    }

    // -----------------------------------------------------------------------
    // Left-border-only style API
    // -----------------------------------------------------------------------

    /**
     * Enables or disables the left-border-only style ({@code alert--left-border}).
     *
     * <p>When enabled, the full perimeter border is replaced with a left accent border (3 px).
     * The accent colour is inherited from the variant's {@code border-color}.</p>
     *
     * @param leftBorder {@code true} to show only the left border, {@code false} to restore
     *                   the full perimeter border
     */
    public void setLeftBorder(boolean leftBorder) {
        if (leftBorder) {
            addClassName(CssClasses.CLASS_ALERT_LEFT_BORDER);
        } else {
            removeClassName(CssClasses.CLASS_ALERT_LEFT_BORDER);
        }
    }
}



