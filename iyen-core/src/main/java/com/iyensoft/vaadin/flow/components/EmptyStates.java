package com.iyensoft.vaadin.flow.components;

import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.icon.Icon;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Common empty-state compositions for data-driven views.
 *
 * <p>Applications can use these presets directly or build a custom {@link Empty} when the
 * empty state needs a domain-specific action or illustration.</p>
 */
public final class EmptyStates {

    private EmptyStates() {
    }

    /**
     * Creates an empty state for a collection that has no records.
     *
     * @param title title to display (not null)
     * @param description optional supporting description
     * @return configured empty state
     */
    public static Empty noItems(String title, String description) {
        return create(LucideIcon.INBOX, title, description);
    }

    /**
     * Creates an empty state for a search or filter that returned no records.
     *
     * @return configured empty state
     */
    public static Empty noResults() {
        return create(LucideIcon.SEARCH, "No results found",
                "Try different search criteria or clear the filters.");
    }

    /**
     * Creates an empty state for a related collection.
     *
     * @param title title to display (not null)
     * @return configured empty state
     */
    public static Empty relatedItems(String title) {
        return create(LucideIcon.LIST, title, null);
    }

    /**
     * Creates an empty state for a related collection with supporting text.
     *
     * @param title title to display (not null)
     * @param description optional supporting description
     * @return configured empty state
     */
    public static Empty relatedItems(String title, String description) {
        return create(LucideIcon.LIST, title, description);
    }

    /**
     * Creates the state for data that could not be loaded.
     *
     * @param title title to display (not null)
     * @param description optional supporting description
     * @param detail optional diagnostic line supplied by the application, e.g. the failed request
     * @param retry what the "Try again" button runs; no button when {@code null}
     * @return configured error state
     */
    public static Empty loadError(String title, String description, String detail, Runnable retry) {
        Empty empty = create(LucideIcon.TRIANGLE_ALERT, title, description);
        empty.setTone(Highlight.AccentColor.ERROR);
        empty.setDetail(detail);
        if (retry != null) {
            empty.setAction(Components.button().text(UIUtils.translate("Try again", "empty.retry")).primary()
                    .withClickListener(e -> retry.run()).build());
        }
        return empty;
    }

    /**
     * Creates the state for a screen or block the user may not see.
     *
     * @param title title to display (not null)
     * @param description optional supporting description
     * @param detail optional diagnostic line supplied by the application, e.g. the missing scope
     * @return configured no-access state
     */
    public static Empty noAccess(String title, String description, String detail) {
        Empty empty = create(LucideIcon.LOCK, title, description);
        empty.setTone(Highlight.AccentColor.WARNING);
        empty.setDetail(detail);
        return empty;
    }

    private static Empty create(LucideIcon icon, String title, String description) {
        Empty empty = Empty.builder()
                .icon(icon.create())
                .title(title)
                .build();
        if (description != null && !description.isBlank()) {
            empty.setDescription(description);
        }
        return empty;
    }
}
