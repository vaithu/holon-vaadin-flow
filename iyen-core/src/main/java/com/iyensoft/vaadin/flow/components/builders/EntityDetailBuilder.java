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

import java.util.function.Function;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultEntityDetailBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;

/**
 * Builder for a complete, responsive master-detail screen. The declaration methods, and the types they use
 * ({@link MasterRow}, {@link Layout}), are inherited from {@link EntityDetailConfigurator}; this builder adds the
 * factory, the accessors a screen reads back from the declaration, and {@link #build()}.
 *
 * <pre>
 * Components.entityDetail(listDefinition)
 *         .entityLookup(id -&gt; service.findById(Long.parseLong(id)))
 *         .initialEntity(service::findFirst)
 *         .breadcrumbPrefix("Catalog", "Products")
 *         .backLinkLabel("Products")
 *         .header(p -&gt; Components.materialHeader()
 *                 .headline(p.getName())
 *                 .subtitle(new Span(p.getSku() + " · " + p.getCategory()))
 *                 .tags(Components.statusBadge(p.getStatus(), StatusBadge.Variant.SUCCESS))
 *                 .build())
 *         .heroStrip(p -&gt; Components.heroStrip().cells(java.util.List.of(
 *                 new HeroStrip.Cell("Stock", String.valueOf(p.getStock()), null, false,
 *                         HeroStrip.ValueVariant.DEFAULT))).build())
 *         .panel("Pricing", p -&gt; Components.keyValueList().asFields()
 *                 .addItem("List price", String.valueOf(p.getPrice()))
 *                 .addItem("Cost", String.valueOf(p.getCost())))
 *         .build();
 * </pre>
 *
 * <p>
 * Like every component builder, {@link #build()} returns the one host component the builder configures; calling it
 * again returns the same instance.
 * </p>
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public interface EntityDetailBuilder<T>
        extends EntityDetailConfigurator<T, EntityDetailBuilder<T>>, ComponentBuilder<Div, EntityDetailBuilder<T>> {

    /**
     * Content of one row in the desktop master pane: the name and amount, a meta line and a status badge.
     *
     * @param title      the name
     * @param meta       the line under the name
     * @param amount     amount, bottom left
     * @param amountTone tone of the amount
     * @param status     status badge text, bottom right
     * @param statusTone tone of the badge
     */
    record MasterRow(String title, String meta, String amount, AccentColor amountTone, String status,
            AccentColor statusTone) {
    }

    /**
     * Creates a builder.
     * @param <T>  the entity type
     * @param list the list definition that provides the master (rows, filters, search)
     * @return a new builder
     */
    static <T> EntityDetailBuilder<T> create(EntityListBuilder<T> list) {
        return new DefaultEntityDetailBuilder<>(list);
    }

    /**
     * Creates a builder that declares its own master pane with {@link #masterList(Consumer)} instead of reusing a list.
     * @param <T>      the entity type
     * @param beanType the entity class
     * @return a new builder
     */
    static <T> EntityDetailBuilder<T> create(Class<T> beanType) {
        return new DefaultEntityDetailBuilder<>(beanType);
    }

    /**
     * @return the status colour mapping declared on the list this detail belongs to
     */
    Function<T, AccentColor> statusTone();

    /**
     * Shows the entity with the given id, from the route. The screen must have been built.
     * @param id the id
     * @return true when found and shown
     */
    boolean openById(String id);

    /**
     * The sequence of the overview: each call adds the next block, top to bottom.
     *
     * @param <T> the entity type
     */
    interface Layout<T> {

        /** The hero strip declared with {@link EntityDetailConfigurator#heroStrip(Function)}. */
        Layout<T> hero();

        /**
         * One declared panel, by its title.
         * @param title the title given to {@code panel}
         * @return this
         */
        Layout<T> panel(String title);

        /** @deprecated use {@link #panel(String)} */
        @Deprecated(forRemoval = true)
        default Layout<T> section(String title) {
            return panel(title);
        }

        /** Every declared panel not placed yet, in the order declared. */
        Layout<T> panels();

        /** @deprecated use {@link #panels()} */
        @Deprecated(forRemoval = true)
        default Layout<T> sections() {
            return panels();
        }

        /** The component declared with {@link EntityDetailConfigurator#detailBody(Function)}. */
        Layout<T> content();

        /**
         * Your own component, on every screen size, built for the item on display and rebuilt when the item changes.
         * On a phone it gets the platform gutter.
         * @param block creates the component for an item
         * @return this
         */
        Layout<T> add(Function<T, Component> block);
    }

    /**
     * Builds the screen once into the host component and returns it.
     * @return the responsive screen
     */
    @Override
    Div build();

    /**
     * Builds the screen once, opened on the given record: the record is read once instead of the initial one first.
     * @param openId the id from the route, or null
     * @return the responsive screen
     */
    Div build(String openId);

}
