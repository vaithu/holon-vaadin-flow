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

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.*;

import java.util.Map;
import java.util.Objects;

/**
 * Route base class for a master-detail screen declared with {@link EntityDetailBuilder}. It installs the screen and
 * opens the entity named by the {@code id} query parameter, so a concrete view is only its route annotation and
 * the declaration returned by {@link #define()}.
 *
 * @param <T> the entity type
 * @since 12.0.1
 */
public abstract class EntityDetailView<T> extends Div implements BeforeEnterObserver {

    private transient EntityDetailBuilder<T> detail;

    /**
     * A detail whose declaration comes from {@link #define()}. The hook runs once, on the first navigation or
     * attach, so it can use the fields the subclass constructor assigned (the injected service).
     */
    protected EntityDetailView() {
        super();
        addClassName(CssClasses.CLASS_ENTITY_DETAIL_ROUTE);
    }

    /**
     * The declaration of the screen, created with {@code Components.entityDetail(...)}.
     *
     * @return the declaration
     */
    protected EntityDetailBuilder<T> define() {
        throw new IllegalStateException(getClass().getName() + " must override define()");
    }

    private void ensureDetail() {
        ensureDetail(null);
    }

    private void ensureDetail(String openId) {
        if (detail == null) {
            detail = Objects.requireNonNull(define(), "define() must not return null");
            removeAll();
            add(detail.build(openId));
        }
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        ensureDetail();
    }

    /**
     * Creates an embedded detail screen with an explicitly selected entity, built at once from the given
     * declaration. Unlike a view built from {@link #define()}, this opens the detail on phones too.
     *
     * @param definition the screen definition
     * @param selectedId the entity to open through the definition's authorized lookup
     */
    protected EntityDetailView(EntityDetailBuilder<T> definition, String selectedId) {
        super();
        addClassName(CssClasses.CLASS_ENTITY_DETAIL_ROUTE);
        this.detail = definition;
        add(definition.build(selectedId));
    }

    /**
     * Opens an entity without relying on a router callback, for embedded screens.
     *
     * @param id the entity identifier
     * @return whether the entity was found and shown
     */
    public final boolean openById(String id) {
        Objects.requireNonNull(id, "id must not be null");
        if (detail == null) {
            ensureDetail(id);
            return true;
        }
        return detail.openById(id);
    }

    /**
     * Opens the detail of an entity. A route that names the id in its template ({@code quotations/:id}) gets it
     * as a route parameter, any other route gets it as the {@code id} query parameter.
     *
     * @param detailView the detail route
     * @param id         the entity id
     */
    public static void navigateTo(Class<? extends Component> detailView, Object id) {
        String value = String.valueOf(id);
        String template = RouteConfiguration.forSessionScope().getTemplate(detailView).orElse("");
        UI ui = UI.getCurrent();
        if (template.contains(":id")) {
            ui.navigate(detailView, new RouteParameters("id", value));
        } else {
            ui.navigate(detailView, QueryParameters.simple(Map.of("id", value)));
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        event.getRouteParameters().get("id")
                .or(() -> event.getLocation().getQueryParameters().getSingleParameter("id"))
                .ifPresent(this::openById);
    }
}
