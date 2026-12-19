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
package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasEnabledConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDashboardWidgetConfigurator;
import com.vaadin.flow.component.Component;

/**
 * Fluent configurator for {@link DashboardWidget} components.
 *
 * @param <C> concrete configurator type (for fluent chaining)
 *
 * @see DashboardWidgetBuilder
 * @see DashboardWidget
 */
public interface DashboardWidgetConfigurator<C extends DashboardWidgetConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C>,
        HasEnabledConfigurator<C> {

    /**
     * Sets the widget title.
     *
     * @param title the title
     * @return this configurator for chaining
     */
    C title(String title);

    /**
     * Sets the widget title from a {@link Localizable} (resolved at call time).
     *
     * @param title the localizable title
     * @return this configurator for chaining
     */
    C title(Localizable title);

    /**
     * Replaces the header content (shown next to the title).
     *
     * @param components the header components
     * @return this configurator for chaining
     */
    C headerContent(Component... components);

    /**
     * Replaces the body content.
     *
     * @param components the body components
     * @return this configurator for chaining
     */
    C content(Component... components);

    /**
     * Appends components to the body content.
     *
     * @param components the components to append
     * @return this configurator for chaining
     */
    C addContent(Component... components);

    /**
     * Sets the widget footprint from a preset. Prefer this over {@link #colspan(int)} /
     * {@link #rowspan(int)}.
     *
     * @param size the preset (not null)
     * @return this configurator for chaining
     * @see WidgetSize
     */
    C size(WidgetSize size);

    /**
     * Sets how many dashboard columns the widget spans. For common footprints prefer
     * {@link #size(WidgetSize)}.
     *
     * @param colspan the column span (&gt;= 1)
     * @return this configurator for chaining
     */
    C colspan(int colspan);

    /**
     * Sets how many grid rows the widget spans.
     *
     * @param rowspan the row span (&gt;= 1)
     * @return this configurator for chaining
     */
    C rowspan(int rowspan);

    /**
     * Sets the stable key identifying the widget in a
     * {@link com.iyensoft.vaadin.flow.components.DashboardLayout DashboardLayout}.
     *
     * @param itemKey the item key (technical, non-localized, unique within the dashboard)
     * @return this configurator for chaining
     * @see DashboardWidget#setItemKey(String)
     */
    C itemKey(String itemKey);

    /**
     * Returns a configurator for an <strong>existing</strong> {@link DashboardWidget} instance.
     *
     * @param widget the widget to configure (not null)
     * @return a {@link BaseDashboardWidgetConfigurator}
     */
    static BaseDashboardWidgetConfigurator configure(DashboardWidget widget) {
        return new DefaultDashboardWidgetConfigurator(widget);
    }

    /**
     * Base configurator type returned by {@link #configure(DashboardWidget)}.
     */
    interface BaseDashboardWidgetConfigurator extends DashboardWidgetConfigurator<BaseDashboardWidgetConfigurator> {
    }
}
