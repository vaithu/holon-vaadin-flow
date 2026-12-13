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

import java.time.LocalDate;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultEntityFormBuilder;
import com.iyensoft.vaadin.flow.lines.LineContext;
import com.iyensoft.vaadin.flow.lines.LineEditor;
import com.iyensoft.vaadin.flow.lines.LineEditorBuilder;
import com.iyensoft.vaadin.flow.timegrid.WeekGridEditor;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;

/**
 * Builder for a complete, responsive "create an entity" screen. The framework owns everything that is the same for
 * every entity: the step cards, the draft badge and progress, validation of every step, the sticky bars and the
 * leave guard on desktop, the phone screen with its Discard and Save bar, copying the entered values into the
 * bean, and navigation back to the list. The application declares only the fields and how the entity is saved.
 *
 * <pre>
 * Components.entityForm(Product.class, Product::new)
 *         .label("product")
 *         .list("Products", ProductsListView.class)
 *         .nameProperty("name")
 *         .step("Basics", "What you sell", s -&gt; s.avatar().fields("name", "sku"))
 *         .step("Pricing", "Price and stock", s -&gt; s.fields("price", "stock"))
 *         .save(p -&gt; { if (service.exists(p.getSku())) { return "SKU already exists"; } service.save(p); return null; })
 *         .build();
 * </pre>
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public interface EntityFormBuilder<T> {

    /**
     * Persists the entered entity.
     *
     * @param <T> the entity type
     */
    @FunctionalInterface
    interface Saver<T> {

        /**
         * @param entity the entity to save
         * @return null when saved, otherwise the message to show the user
         */
        String save(T entity);
    }

    /**
     * Fields of one step.
     */
    interface Step<T> {

        /**
         * Adds the avatar picker bound to the name property, above the fields.
         * @return this
         */
        Step<T> avatar();

        /**
         * Bean properties shown in this step, in order. The input type comes from the property type, the label
         * from the property name and the required marker from {@code @NotBlank}/{@code @NotNull} on the entity.
         * @param properties the bean property names
         * @return this
         */
        Step<T> fields(String... properties);

        /**
         * Marks a property as read-only in this step. If the step declares its fields explicitly and does not
         * already contain the property, it is appended. When fields are implicit, the property remains part of the
         * bean's default editable fields and is rendered read-only.
         * @param property the bean property
         * @return this
         */
        Step<T> readOnly(String property);

        /**
         * Renders a String property as a select over fixed choices (enum properties need no declaration).
         * @param property the bean property
         * @param items    the choices
         * @return this
         */
        Step<T> choices(String property, List<String> items);

        /**
         * Renders a boolean property as a switch with the given label.
         * @param property the bean property
         * @param label    the label next to the switch
         * @return this
         */
        Step<T> toggle(String property, String label);

        /**
         * Overrides the generated label of a property.
         * @param property the bean property
         * @param label    the label
         * @return this
         */
        Step<T> label(String property, String label);

        /**
         * Adds editable document lines (quotation, invoice or order items) below the step's fields. Columns, taxes
         * and discounts follow the context: whenever another field of the form changes (country, customer…), the
         * context is computed again from the entered values and the lines switch to it, keeping what was typed.
         * Save is refused while a line is invalid.
         *
         * <pre>{@code
         * .step("Items", "What is quoted", s -> s.lines(
         *         () -> LineEditor.builder(schemas, taxes).discountPolicy(agreements).requireLines(),
         *         q -> LineContext.of(LineContext.COUNTRY, q.getCountry(), LineContext.CUSTOMER, q.getCustomer()),
         *         (q, lines) -> q.setLines(lines.getLines())))
         * }</pre>
         *
         * @param editor  configures a new line editor (the form sets its context)
         * @param context the line context of the entered entity
         * @param into    copies the lines and totals into the entity before it is saved
         * @return this
         */
        Step<T> lines(Supplier<LineEditorBuilder> editor, Function<T, LineContext> context,
                BiConsumer<T, LineEditor> into);

        /**
         * Adds a weekly hours grid (a row per project, a column per day) below the step's fields. When another field
         * changes, the week is computed again from the entered values and the grid moves to it, keeping the hours.
         * Save is refused while the grid is invalid (more than 24 hours on a day).
         *
         * <pre>{@code
         * .step("Hours", "", s -> s.weekGrid(
         *         () -> WeekGridEditor.create(LocalDate.now()).available(projects),
         *         t -> t.getWeekStart(),
         *         (t, grid) -> t.setHours(grid.hours())))
         * }</pre>
         *
         * @param editor  creates the grid, with its available rows
         * @param weekOf  the first day of the week of the entered entity
         * @param into    copies the hours into the entity before it is saved
         * @return this
         */
        Step<T> weekGrid(Supplier<WeekGridEditor> editor, Function<T, LocalDate> weekOf,
                BiConsumer<T, WeekGridEditor> into);
    }

    /**
     * The built screen, consumed by {@code EntityFormView}.
     *
     * @param <T> the entity type
     */
    interface Form<T> {

        /** @return singular lower-case label, e.g. "product" */
        String label();

        /** @return progress label */
        String progressLabel();

        /** @return breadcrumb back to the list */
        BreadcrumbsItem listCrumb();

        /** @return the step cards */
        List<FormStepCard> steps();

        /** @return the current value of the name property */
        String displayName();

        /**
         * @param callback runs when the name changes
         */
        void onNameChange(Runnable callback);

        /**
         * Validates, copies the values into the entity and saves it.
         * @return true when saved
         */
        boolean save();

        /**
         * @return the number of editable (not read-only) properties bound by the field panels of all steps. Toggles
         *         (switches) and choice fields are bound properties and count like any other input
         */
        int inputFieldCount();

        /**
         * @return the number of steps that hold custom content (document lines or a week grid) instead of, or in
         *         addition to, bound properties. They are not counted by {@link #inputFieldCount()}
         */
        int customContentCount();

    }

    /**
     * Creates a builder.
     * @param <T>     the entity type
     * @param type    the entity class
     * @param factory creates an empty entity
     * @return a new builder
     */
    static <T> EntityFormBuilder<T> create(Class<T> type, Supplier<T> factory) {
        return new DefaultEntityFormBuilder<>(type, factory);
    }

    /**
     * Singular lower-case entity label used in titles and buttons, e.g. "customer".
     * @param label the label
     * @return this
     */
    EntityFormBuilder<T> label(String label);

    /**
     * The list screen to return to.
     * @param title  the list title, shown as back label and breadcrumb
     * @param target the list route class
     * @return this
     */
    EntityFormBuilder<T> list(String title, Class<? extends Component> target);

    /**
     * The list screen to return to, taken from its declaration: the title it was given and the
     * {@linkplain EntityListBuilder#route(Class) route} it declared.
     * <pre>{@code .list(SuppliersListView.definition(service))}</pre>
     * @param list the list declaration
     * @return this
     */
    EntityFormBuilder<T> list(EntityListBuilder<?> list);

    /**
     * Property whose value names the draft in the header and avatar.
     * @param property the bean property
     * @return this
     */
    EntityFormBuilder<T> nameProperty(String property);

    /**
     * Initial values of a new entity.
     * @param defaults sets the defaults
     * @return this
     */
    EntityFormBuilder<T> defaults(Consumer<T> defaults);

    /**
     * Edits an existing entity instead of creating a new one: the built form is bound to the given bean, and the
     * {@link #defaults(Consumer) defaults} are not applied.
     * @param bean the entity to edit
     * @return this
     */
    EntityFormBuilder<T> existing(T bean);

    /**
     * Progress bar label, "Profile" by default.
     * @param label the label
     * @return this
     */
    EntityFormBuilder<T> progressLabel(String label);

    /**
     * Adds a step card.
     * @param title    the title
     * @param subtitle the subtitle
     * @param config   declares the fields
     * @return this
     */
    EntityFormBuilder<T> step(String title, String subtitle, Consumer<Step<T>> config);

    /**
     * How the entity is saved.
     * @param saver the saver
     * @return this
     */
    EntityFormBuilder<T> save(Saver<T> saver);

    /**
     * @return the responsive screen
     */
    Form<T> build();

}
