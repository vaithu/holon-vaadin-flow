/*
 * Copyright 2016-2026 Axioma srl.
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
package com.iyensoft.vaadin.flow.components.builders;

import java.util.function.Consumer;

import com.vaadin.flow.component.Component;

/**
 * Declarations of an "entity form" screen: what the entity is called, where the form returns to, its steps and how
 * the entity is saved. {@link EntityFormBuilder} adds {@link EntityFormBuilder#build() build()}.
 *
 * @param <T> the entity type
 * @param <C> the concrete configurator type
 *
 * @since 12.0.1
 */
public interface EntityFormConfigurator<T, C extends EntityFormConfigurator<T, C>> {

    /**
     * Singular lower-case entity label used in titles and buttons, e.g. "customer".
     * @param label the label
     * @return this
     */
    C entityLabel(String label);

    /**
     * The list screen to return to.
     * @param title  the list title, shown as back label and breadcrumb
     * @param target the list route class
     * @return this
     */
    C returnToList(String title, Class<? extends Component> target);

    /**
     * The detail screen a saved record is shown on, so the form needs no list declaration.
     * @param target   the detail route class
     * @param identity the id of the saved entity, used as the route parameter
     * @return this
     */
    C navigateToDetail(Class<? extends Component> target, java.util.function.Function<T, ?> identity);

    /**
     * Convenience overload that takes the return label and route from the list declaration. Prefer
     * {@link #returnToList(String, Class)} so the form owns its back label and destination independently.
     * <pre>{@code .list(new SuppliersListView(service).define())}</pre>
     * @param list the list declaration
     * @return this
     */
    C returnToList(EntityListBuilder<?> list);

    /**
     * Property whose value names the draft in the header and avatar.
     * @param property the bean property
     * @return this
     */
    C entityNameProperty(String property);

    /**
     * Initial values of a new entity.
     * @param defaults sets the defaults
     * @return this
     */
    C initialValues(Consumer<T> defaults);

    /**
     * Edits an existing entity instead of creating a new one: the built form is bound to the given bean, and the
     * {@link #initialValues(Consumer) defaults} are not applied.
     * @param bean the entity to edit
     * @return this
     */
    C entityToEdit(T bean);

    /**
     * Progress bar label, "Profile" by default.
     * @param label the label
     * @return this
     */
    C stepProgressLabel(String label);

    /**
     * Adds a step card.
     * @param title    the title
     * @param subtitle the subtitle
     * @param config   declares the fields
     * @return this
     */
    C formStep(String title, String subtitle, Consumer<EntityFormBuilder.Step<T>> config);

    /**
     * How the entity is saved.
     * @param saver the saver
     * @return this
     */
    C saveEntity(EntityFormBuilder.Saver<T> saver);

}
