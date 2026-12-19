package com.iyensoft.vaadin.flow.components.builders;

/**
 * What an entity detail looks like on one kind of device. A presentation holds only the options that make sense for
 * that device: a phone one declares quick-action tiles, a desktop one the header icon buttons. Pass them to
 * {@link EntityDetailBuilder#applyPresentation(DetailPresentation)}; the panels, hero, tabs and actions shared by every device stay on
 * the builder.
 *
 * @param <T> the entity type
 */
public sealed interface DetailPresentation<T> permits DesktopDetailPresentation, PhoneDetailPresentation {

    /**
     * Replays this presentation's options onto the detail. Called by {@link EntityDetailBuilder#applyPresentation(DetailPresentation)}.
     */
    void applyTo(com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T> detail);
}
