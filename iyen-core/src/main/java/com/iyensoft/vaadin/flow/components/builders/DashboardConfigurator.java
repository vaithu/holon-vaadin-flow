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

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasEnabledConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.DashboardLayout;
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultDashboardConfigurator;
import com.vaadin.flow.component.ComponentEventListener;

/**
 * Fluent configurator for {@link Dashboard} components.
 *
 * <p>Covers the responsive column model, spacing, edit mode, content (widgets and sections) and
 * edit listeners, plus the standard Holon Platform component properties inherited from
 * {@link ComponentConfigurator}, {@link HasSizeConfigurator}, {@link HasStyleConfigurator} and
 * {@link HasEnabledConfigurator}.
 *
 * @param <C> concrete configurator type (for fluent chaining)
 *
 * @see DashboardBuilder
 * @see Dashboard
 */
public interface DashboardConfigurator<C extends DashboardConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C>,
        HasEnabledConfigurator<C> {

    /**
     * Sets a fixed number of dashboard columns at all viewport sizes (clears per-breakpoint values).
     *
     * @param columns 1, 2, 3, 4, 6 or 12
     * @return this configurator for chaining
     * @see Dashboard#setColumns(int)
     */
    C columns(int columns);

    /**
     * Sets the number of dashboard columns from the given breakpoint upwards (mobile-first).
     *
     * @param mode the breakpoint ({@code MOBILE, TABLET, DESKTOP, LARGE_DESKTOP, ULTRA_WIDE})
     * @param columns 1, 2, 3, 4, 6 or 12
     * @return this configurator for chaining
     * @see Dashboard#setColumns(ViewMode, int)
     */
    C columns(ViewMode mode, int columns);

    /**
     * Sets the minimum height of a grid row (e.g. {@code "12rem"}).
     *
     * @param height CSS length
     * @return this configurator for chaining
     */
    C minimumRowHeight(String height);

    /**
     * Sets the gap between items (e.g. {@code "1.5rem"}).
     *
     * @param gap CSS length
     * @return this configurator for chaining
     */
    C gap(String gap);

    /**
     * Sets the inner padding of the dashboard.
     *
     * @param padding CSS padding value
     * @return this configurator for chaining
     */
    C padding(String padding);

    /**
     * Enables dense grid packing.
     *
     * @param denseLayout whether smaller items should back-fill gaps
     * @return this configurator for chaining
     */
    C denseLayout(boolean denseLayout);

    /**
     * Enables or disables edit mode (toolbar + drag and drop).
     *
     * @param editable whether the dashboard is editable
     * @return this configurator for chaining
     */
    C editable(boolean editable);

    /**
     * Sets the edit toolbar labels.
     *
     * @param i18n the labels (not null)
     * @return this configurator for chaining
     */
    C i18n(Dashboard.I18n i18n);

    /**
     * Appends widgets at the top level of the dashboard.
     *
     * @param widgets the widgets to add
     * @return this configurator for chaining
     */
    C add(DashboardWidget... widgets);

    /**
     * Appends an existing section.
     *
     * @param section the section to add (not null)
     * @return this configurator for chaining
     */
    C addSection(DashboardSection section);

    /**
     * Appends a new section with the given title and widgets.
     *
     * @param title the section title
     * @param widgets the section widgets
     * @return this configurator for chaining
     */
    C addSection(String title, DashboardWidget... widgets);

    /**
     * Appends a new section with the given localizable title and widgets.
     *
     * @param title the section title
     * @param widgets the section widgets
     * @return this configurator for chaining
     */
    C addSection(Localizable title, DashboardWidget... widgets);

    /**
     * Applies a previously saved layout to the items added so far. Call it after every widget and
     * section has been added.
     *
     * @param layout the layout to apply; {@code null} (nothing saved yet) keeps the coded order
     * @return this configurator for chaining
     * @see Dashboard#setLayout(DashboardLayout)
     */
    C layout(DashboardLayout layout);

    /**
     * Adds a listener notified when the user moves an item.
     *
     * @param listener the listener (not null)
     * @return this configurator for chaining
     */
    C withItemMovedListener(ComponentEventListener<Dashboard.ItemMovedEvent> listener);

    /**
     * Adds a listener notified when the user resizes a widget.
     *
     * @param listener the listener (not null)
     * @return this configurator for chaining
     */
    C withItemResizedListener(ComponentEventListener<Dashboard.ItemResizedEvent> listener);

    /**
     * Adds a listener notified when the user removes an item.
     *
     * @param listener the listener (not null)
     * @return this configurator for chaining
     */
    C withItemRemovedListener(ComponentEventListener<Dashboard.ItemRemovedEvent> listener);

    /**
     * Returns a configurator for an <strong>existing</strong> {@link Dashboard} instance.
     *
     * @param dashboard the dashboard to configure (not null)
     * @return a {@link BaseDashboardConfigurator}
     */
    static BaseDashboardConfigurator configure(Dashboard dashboard) {
        return new DefaultDashboardConfigurator(dashboard);
    }

    /**
     * Base configurator type returned by {@link #configure(Dashboard)}.
     */
    interface BaseDashboardConfigurator extends DashboardConfigurator<BaseDashboardConfigurator> {
    }
}
