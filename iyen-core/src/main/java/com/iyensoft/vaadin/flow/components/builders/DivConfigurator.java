/*
 * Copyright 2016-2018 Axioma srl.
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

import com.holonplatform.vaadin.flow.components.CssClasses;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasComponentsConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasTitleConfigurator;
import com.holonplatform.vaadin.flow.components.builders.LabelBuilder;

import com.holonplatform.vaadin.flow.components.HasComponent;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDivConfigurator;
import com.holonplatform.vaadin.flow.internal.utility.*;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;

import java.util.function.Consumer;

/**
 * Configurator for {@link com.vaadin.flow.component.html.Div} type components.
 *
 * @param <C> Concrete configurator type
 * @since 5.5.4
 */
public interface DivConfigurator<C extends DivConfigurator<C>> extends HasComponentsConfigurator<C>,
        HasStyleConfigurator<C>, HasSizeConfigurator<C>, ComponentConfigurator<C>,
        HasTitleConfigurator<C> {

    C add(String title, Component... components);

    C add(String title, HasComponent... components);

    default C card() {
        return styleName(CssClasses.CLASS_CARD_2);
    }

    C responsive();

    C gridLayout(int columns);
    C gridLayout(String... styles);

    C horizontalRule();
    C horizontalRule(String... styles);
    C horizontalRule(int size, String... styles);

    default C horizontalRule(Background background) {
        return horizontalRule(background.getClassName());
    }

    C title(LabelBuilder<H4> title);

    default C title(LabelBuilder<H4> title, boolean horizontalRule) {
        if (horizontalRule) {
            return title(title).horizontalRule();
        }
        return title(title);
    }

    C title(Component prefix, String title);

    C add(int columnSpan, Component... components);
    C add(int columnSpan, HasComponent... components);

    C add(ColumnSpan columnSpan, Component... components);

    C add(RowSpan rowSpan, Component... components);

    C add(ColumnSpan columnSpan, RowSpan rowSpan, Component... components);

    default C row(GridRow rows) {
        return styleName(rows.getValue());
    }

    default C column(GridColumn column) {
        return styleName(column.getValue());
    }

    default C display(Display display) {
        return styleName(display.getClassName());
    }

    C configure(Consumer<DivConfigurator<C>> configurator);
    /**
     * Get a new {@link DivConfigurator} for given component.
     *
     * @param component The component to create (not null)
     * @return A new {@link DivConfigurator}
     */
    static BaseDivConfigurator configure(Div component) {
        return new DefaultDivConfigurator(component);
    }

    /**
     * Base configurator.
     */
    interface BaseDivConfigurator extends DivConfigurator<BaseDivConfigurator> {

    }

}
