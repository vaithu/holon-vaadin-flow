/*
 * Copyright 2016-2024 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.iyensoft.vaadin.flow.internal.components;

import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.Property;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.builders.BeanPropertyInputFormBuilder;
import com.vaadin.flow.component.Component;

import java.util.List;

/**
 * Internal support for {@code EntityFormPanel}'s per-field input bindings: replacing the
 * default auto-generated input for a field with a pre-built {@link Input}, either by bean
 * field name or by a typed {@link PathProperty} reference, plus the shared resolution of a
 * Holon {@link Property} back to the bean field name it corresponds to.
 *
 * <p>Extracted out of {@code EntityFormPanel} so that every builder variant shares a single
 * implementation of this behaviour instead of re-declaring it.</p>
 */
public final class EntityFormBindingSupport {

    private EntityFormBindingSupport() {
    }

    /**
     * Resolves the bean field name backing a Holon {@link Property}.
     * <p>
     * For {@link PathProperty} instances (the common case for bean-derived properties)
     * the {@link PathProperty#relativeName() relative name} is used, since it matches the
     * bean field name expected by the {@code String}-based overloads. For any other
     * {@link Property} implementation, {@link Property#getName()} is used as a fallback.
     * </p>
     *
     * @param property the property to resolve the field name for (not null)
     * @return the resolved field name
     */
    public static String fieldNameOf(Property<?> property) {
        return property instanceof PathProperty<?> pathProperty
               ? pathProperty.relativeName()
               : property.getName();
    }

    /**
     * Internal holder for a field-name bind call.
     */
    public record FieldBinding(String fieldName, Input<?> input) {
    }

    /**
     * Internal holder for a typed {@link PathProperty} bind call.
     */
    public record PathPropertyBinding<V>(PathProperty<V> property, Input<V> input) {
    }

    /**
     * Applies stored {@link FieldBinding}s to the given form builder.
     * Each binding looks up the property by field name and, if found, replaces
     * the default auto-generated input with the supplied one.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T, C extends Component> void applyFieldBindings(
            BeanPropertyInputFormBuilder<C, T> beanFormBuilder,
            List<FieldBinding> fieldBindings) {
        if (fieldBindings == null || fieldBindings.isEmpty()) return;
        for (FieldBinding binding : fieldBindings) {
            beanFormBuilder.property(binding.fieldName()).ifPresent(p -> {
                final Input input = binding.input();
                beanFormBuilder.configure(f -> f.bind((Property) p, prop -> input));
            });
        }
    }

    /**
     * Applies stored {@link PathPropertyBinding}s to the given form builder.
     * Binds each typed {@link PathProperty} directly without a name lookup.
     */
    public static <T, C extends Component> void applyPathPropertyBindings(
            BeanPropertyInputFormBuilder<C, T> beanFormBuilder,
            List<PathPropertyBinding<?>> pathPropertyBindings) {
        if (pathPropertyBindings == null || pathPropertyBindings.isEmpty()) return;
        for (PathPropertyBinding<?> binding : pathPropertyBindings) {
            applyPathPropertyBinding(beanFormBuilder, binding);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T, V, C extends Component> void applyPathPropertyBinding(
            BeanPropertyInputFormBuilder<C, T> beanFormBuilder,
            PathPropertyBinding<V> binding) {
        final Input input = binding.input();
        beanFormBuilder.configure(f -> f.bind((Property) binding.property(), prop -> input));
    }
}

