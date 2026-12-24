package com.iyensoft.vaadin.flow.components.builders;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * The desktop presentation of an entity detail: icon buttons in the header.
 *
 * @param <T> the entity type
 */
public final class DesktopDetailPresentation<T> implements DetailPresentation<T> {

    private final List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T>>> options;

    private DesktopDetailPresentation(List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T>>> options) {
        this.options = List.copyOf(options);
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    @Override
    public void applyTo(com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T> detail) {
        options.forEach(option -> option.accept(detail));
    }

    public static final class Builder<T> {

        private final List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T>>> options = new ArrayList<>();

        private Builder() {
        }

        public Builder<T> iconAction(LucideIcon icon, String label, Consumer<T> handler) {
            options.add(detail -> detail.iconAction(icon, label, handler));
            return this;
        }

        public Builder<T> iconAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
            options.add(detail -> detail.iconAction(icon, label, visibleFor, handler));
            return this;
        }

        public DesktopDetailPresentation<T> build() {
            return new DesktopDetailPresentation<>(options);
        }
    }
}
