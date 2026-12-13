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
package com.iyensoft.vaadin.flow.internal.components.entity;

import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;

/**
 * Route base class for a master-detail screen declared with {@link EntityDetailBuilder}. It installs the screen and
 * opens the entity named by the {@code id} query parameter, so a concrete view is only its route annotation and
 * the declaration, passed to the constructor.
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public abstract class EntityDetailView<T> extends Div implements BeforeEnterObserver {

    private final transient EntityDetailBuilder.Detail<T> detail;

    protected EntityDetailView(EntityDetailBuilder<T> definition) {
        super();
        setHeightFull();
        this.detail = definition.build();
        add(detail.component());
    }

    /**
     * Creates an embedded detail screen with an explicitly selected entity.
     * Unlike the default constructor, this opens the detail on phones too.
     *
     * @param definition the screen definition
     * @param selectedId the entity to open through the definition's authorized lookup
     */
    protected EntityDetailView(EntityDetailBuilder<T> definition, String selectedId) {
        this(definition);
        openById(selectedId);
    }

    /**
     * Opens an entity without relying on a router callback, for embedded screens.
     *
     * @param id the entity identifier
     * @return whether the entity was found and shown
     */
    public final boolean openById(String id) {
        return detail.openById(java.util.Objects.requireNonNull(id, "id must not be null"));
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        event.getLocation().getQueryParameters().getParameters().getOrDefault("id", java.util.List.of()).stream()
                .findFirst().ifPresent(this::openById);
    }
}
