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

import java.util.Objects;

import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.vaadin.flow.component.html.Div;

/**
 * Route base class for a list screen declared with {@link EntityListBuilder}. It installs the screen, so a
 * concrete view is only its route annotation and the declaration, passed to the constructor. It mirrors
 * {@link EntityDetailView} and {@link EntityFormView}.
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public abstract class EntityListView<T> extends Div {

    protected EntityListView(EntityListBuilder<T> definition) {
        super();
        Objects.requireNonNull(definition, "Definition must not be null");
        setHeightFull();
        add(definition.build());
    }
}
