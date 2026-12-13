package com.holonplatform.vaadin.flow.ai.datastore;

/**
 * Asks the user to approve a write the AI wants to perform.
 *
 * <p>{@link #confirm(String)} is called from the tool-execution thread (a background thread when
 * the provider streams, or runs in the background) and may block until the user answers. It must
 * not be called while holding the Vaadin session lock.
 *
 * @see DialogActionConfirmer
 */
@FunctionalInterface
public interface ActionConfirmer {

    /**
     * @param description what will happen, from {@link AITool#describeAction}
     * @return {@code true} only if the user explicitly approved
     */
    boolean confirm(String description);

}
