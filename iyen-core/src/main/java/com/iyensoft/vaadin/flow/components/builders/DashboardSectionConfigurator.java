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
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDashboardSectionConfigurator;
import com.vaadin.flow.component.Component;

/**
 * Fluent configurator for {@link DashboardSection} components.
 *
 * @param <C> concrete configurator type (for fluent chaining)
 *
 * @see DashboardSectionBuilder
 * @see DashboardSection
 */
public interface DashboardSectionConfigurator<C extends DashboardSectionConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C>,
        HasEnabledConfigurator<C> {

    /**
     * Sets the section title.
     *
     * @param title the title
     * @return this configurator for chaining
     */
    C title(String title);

    /**
     * Sets the section title from a {@link Localizable} (resolved at call time).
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
     * Appends widgets to the section.
     *
     * @param widgets the widgets to add
     * @return this configurator for chaining
     */
    C add(DashboardWidget... widgets);

    /**
     * Sets the stable key identifying the section in a
     * {@link com.iyensoft.vaadin.flow.components.DashboardLayout DashboardLayout}.
     *
     * @param itemKey the item key (technical, non-localized, unique within the dashboard)
     * @return this configurator for chaining
     * @see DashboardSection#setItemKey(String)
     */
    C itemKey(String itemKey);

    /**
     * Returns a configurator for an <strong>existing</strong> {@link DashboardSection} instance.
     *
     * @param section the section to configure (not null)
     * @return a {@link BaseDashboardSectionConfigurator}
     */
    static BaseDashboardSectionConfigurator configure(DashboardSection section) {
        return new DefaultDashboardSectionConfigurator(section);
    }

    /**
     * Base configurator type returned by {@link #configure(DashboardSection)}.
     */
    interface BaseDashboardSectionConfigurator extends DashboardSectionConfigurator<BaseDashboardSectionConfigurator> {
    }
}
