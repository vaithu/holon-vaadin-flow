package com.iyensoft.vaadin.flow.internal.components.builders;

import java.util.function.Consumer;
import java.util.function.Predicate;

import com.vaadin.flow.component.icon.VaadinIcon;

/** Internal target for options applied by entity-detail device presentations. */
public interface EntityDetailPresentationTarget<T> {

    EntityDetailPresentationTarget<T> tile(VaadinIcon icon, String label, Consumer<T> handler);

    EntityDetailPresentationTarget<T> tile(VaadinIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    EntityDetailPresentationTarget<T> iconAction(VaadinIcon icon, String label, Consumer<T> handler);

    EntityDetailPresentationTarget<T> iconAction(VaadinIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);
}