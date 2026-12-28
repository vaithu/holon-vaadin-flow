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
import java.util.Objects;

import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;

/**
 * Route base class for a list screen declared with {@link EntityListBuilder}. It installs the screen, so a
 * concrete view is only its route annotation and the declaration returned by {@link #define()}. It mirrors
 * {@link EntityDetailView} and {@link EntityFormView}.
 * <p>
 * The phone feed draws media rows on the client, so it loads the web components and the badge styles those rows use.
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
@JsModule("@vaadin/card/vaadin-card.js")
@JsModule("@vaadin/avatar/vaadin-avatar.js")
@JsModule("@vaadin/icon/vaadin-icon.js")
@StyleSheet("context://status-badge.css")
public abstract class EntityListView<T> extends Div {

    private boolean installed;

    /**
     * A list whose declaration comes from {@link #define()}. The hook runs once, when the view is attached, so it
     * can use the fields the subclass constructor assigned (the injected service).
     */
    protected EntityListView() {
        super();
        addClassName(CssClasses.CLASS_ENTITY_LIST_ROUTE);
    }

    /**
     * The declaration of the screen, created with {@code Components.entityList(...)}. Another screen that is built
     * over this list (a detail's master pane, a form's back target) calls it on a new instance of the view.
     * @return the declaration
     */
    protected EntityListBuilder<T> define() {
        throw new IllegalStateException(getClass().getName() + " must override define()");
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        if (!installed) {
            installed = true;
            add(Objects.requireNonNull(define(), "define() must not return null").build());
        }
    }
}
