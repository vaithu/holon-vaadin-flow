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
package com.iyensoft.vaadin.flow.internal.components.builders;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.function.SerializableFunction;

/**
 * Renderer of a phone feed that draws its records on the client and hosts server components only for the few
 * entries that need them (the controls and the tail).
 * <p>
 * Records render from a Lit template, so a record costs no server component, listener or element. An entry for which
 * {@code hosted} returns a component renders that component instead. The template is chosen by the {@code lit}
 * property, which the caller must register: true for a record, false for a hosted entry.
 *
 * @param <E> the feed entry type
 */
final class FeedRowRenderer<E> extends ComponentRenderer<Component, E> {

    /** The property that tells a record (true) from a hosted component entry (false). */
    static final String RECORD = "lit";

    private final String recordTemplate;

    /**
     * @param hosted the component for a hosted entry, null for a record
     * @param recordTemplate the Lit template content of a record
     */
    FeedRowRenderer(SerializableFunction<E, Component> hosted, String recordTemplate) {
        super(hosted);
        this.recordTemplate = recordTemplate;
    }

    @Override
    protected String getTemplateExpression() {
        return "${item." + RECORD + " ? html`" + recordTemplate
                + "` : Vaadin.FlowComponentHost.getNode(appId, item.nodeid)}";
    }
}
