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

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDashboardWidgetBuilder;

/**
 * Fluent builder to create and configure {@link DashboardWidget} components.
 *
 * <pre>{@code
 * DashboardWidget widget = DashboardWidget.builder()
 *     .title("Revenue")
 *     .headerContent(periodSelector)
 *     .content(revenueChart)
 *     .size(WidgetSize.LARGE)
 *     .build();
 * }</pre>
 *
 * @see DashboardWidgetConfigurator
 * @see DashboardWidget
 */
public interface DashboardWidgetBuilder
        extends DashboardWidgetConfigurator<DashboardWidgetBuilder>,
        ComponentBuilder<DashboardWidget, DashboardWidgetBuilder> {

    /**
     * Create a new {@link DashboardWidgetBuilder}.
     *
     * @return a new {@link DashboardWidgetBuilder}
     */
    static DashboardWidgetBuilder create() {
        return new DefaultDashboardWidgetBuilder();
    }

    /**
     * Create a new {@link DashboardWidgetBuilder} for the given {@link DashboardWidget}.
     *
     * @param widget the widget to build (not null)
     * @return a new {@link DashboardWidgetBuilder}
     */
    static DashboardWidgetBuilder create(DashboardWidget widget) {
        return new DefaultDashboardWidgetBuilder(widget);
    }
}
