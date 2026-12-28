package com.iyensoft.vaadin.flow.components.builders;

/**
 * What an entity list looks like on one kind of device. A presentation holds only the options that make sense for
 * that device, so a phone presentation cannot declare columns and a desktop one cannot declare media rows. Pass them
 * to {@link EntityListBuilder#on(ListPresentation)}; the data and behaviour shared by every device stay on the
 * builder.
 *
 * @param <T> the entity type
 */
public sealed interface ListPresentation<T> permits DesktopListPresentation, PhoneListPresentation {

    /**
     * Replays this presentation's options onto the list. Called by {@link EntityListBuilder#on(ListPresentation)}.
     */
    void applyTo(com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget<T> list);
}
