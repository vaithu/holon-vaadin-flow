package com.iyensoft.vaadin.flow.components.builders;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * The phone presentation of an entity detail: a row of quick-action tiles under the header.
 *
 * @param <T> the entity type
 */
public final class PhoneDetailPresentation<T> implements DetailPresentation<T> {

    private final List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T>>> options;

    private PhoneDetailPresentation(List<Consumer<com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget<T>>> options) {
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

        public Builder<T> tile(LucideIcon icon, String label, Consumer<T> handler) {
            options.add(detail -> detail.tile(icon, label, handler));
            return this;
        }

        public Builder<T> tile(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
            options.add(detail -> detail.tile(icon, label, visibleFor, handler));
            return this;
        }

        public PhoneDetailPresentation<T> build() {
            return new PhoneDetailPresentation<>(options);
        }
    }
}
