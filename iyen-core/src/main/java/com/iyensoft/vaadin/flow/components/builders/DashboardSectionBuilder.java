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
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDashboardSectionBuilder;

/**
 * Fluent builder to create and configure {@link DashboardSection} components.
 *
 * <pre>{@code
 * DashboardSection team = DashboardSection.builder()
 *     .title("Team")
 *     .itemKey("team")
 *     .add(onCallWidget, deploysWidget)
 *     .build();
 * }</pre>
 *
 * @see DashboardSectionConfigurator
 * @see DashboardSection
 */
public interface DashboardSectionBuilder
        extends DashboardSectionConfigurator<DashboardSectionBuilder>,
        ComponentBuilder<DashboardSection, DashboardSectionBuilder> {

    /**
     * Create a new {@link DashboardSectionBuilder}.
     *
     * @return a new {@link DashboardSectionBuilder}
     */
    static DashboardSectionBuilder create() {
        return new DefaultDashboardSectionBuilder();
    }

    /**
     * Create a new {@link DashboardSectionBuilder} for the given {@link DashboardSection}.
     *
     * @param section the section to build (not null)
     * @return a new {@link DashboardSectionBuilder}
     */
    static DashboardSectionBuilder create(DashboardSection section) {
        return new DefaultDashboardSectionBuilder(section);
    }
}
