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
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDashboardBuilder;

/**
 * Fluent builder to create and configure {@link Dashboard} components.
 *
 * <pre>{@code
 * Dashboard dashboard = Dashboard.builder()
 *     .columns(1).columns(ViewMode.TABLET, 2).columns(ViewMode.DESKTOP, 4)
 *     .minimumRowHeight("10rem")
 *     .add(revenueWidget, ordersWidget)
 *     .addSection(DashboardSection.builder().title("Operations").itemKey("operations")
 *         .add(stockWidget, shipmentsWidget).build())
 *     .layout(layoutRepository.find(userId).orElse(null))
 *     .editable(true)
 *     .withItemResizedListener(e -> layoutRepository.save(userId, e.getSource().getLayout()))
 *     .fullWidth()
 *     .build();
 * }</pre>
 *
 * @see DashboardConfigurator
 * @see Dashboard
 */
public interface DashboardBuilder
        extends DashboardConfigurator<DashboardBuilder>,
        ComponentBuilder<Dashboard, DashboardBuilder> {

    /**
     * Create a new {@link DashboardBuilder}.
     *
     * @return a new {@link DashboardBuilder}
     */
    static DashboardBuilder create() {
        return new DefaultDashboardBuilder();
    }

    /**
     * Create a new {@link DashboardBuilder} for the given {@link Dashboard}.
     *
     * @param dashboard the dashboard to build (not null)
     * @return a new {@link DashboardBuilder}
     */
    static DashboardBuilder create(Dashboard dashboard) {
        return new DefaultDashboardBuilder(dashboard);
    }
}
