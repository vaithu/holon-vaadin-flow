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
package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import java.util.Optional;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.DashboardLayout;
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.components.builders.DashboardConfigurator;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;

/**
 * Base {@link DashboardConfigurator} implementation delegating to the wrapped {@link Dashboard}.
 *
 * @param <C> concrete configurator type
 */
public abstract class AbstractDashboardConfigurator<C extends DashboardConfigurator<C>>
        extends AbstractComponentConfigurator<Dashboard, C>
        implements DashboardConfigurator<C> {

    public AbstractDashboardConfigurator(Dashboard component) {
        super(component);
    }

    @Override
    public C columns(int columns) {
        getComponent().setColumns(columns);
        return getConfigurator();
    }

    @Override
    public C columns(ViewMode mode, int columns) {
        getComponent().setColumns(mode, columns);
        return getConfigurator();
    }

    @Override
    public C minimumRowHeight(String height) {
        getComponent().setMinimumRowHeight(height);
        return getConfigurator();
    }

    @Override
    public C gap(String gap) {
        getComponent().setGap(gap);
        return getConfigurator();
    }

    @Override
    public C padding(String padding) {
        getComponent().setPadding(padding);
        return getConfigurator();
    }

    @Override
    public C denseLayout(boolean denseLayout) {
        getComponent().setDenseLayout(denseLayout);
        return getConfigurator();
    }

    @Override
    public C editable(boolean editable) {
        getComponent().setEditable(editable);
        return getConfigurator();
    }

    @Override
    public C i18n(Dashboard.I18n i18n) {
        getComponent().setI18n(i18n);
        return getConfigurator();
    }

    @Override
    public C add(DashboardWidget... widgets) {
        getComponent().add(widgets);
        return getConfigurator();
    }

    @Override
    public C addSection(DashboardSection section) {
        getComponent().add(section);
        return getConfigurator();
    }

    @Override
    public C addSection(String title, DashboardWidget... widgets) {
        getComponent().addSection(title).add(widgets);
        return getConfigurator();
    }

    @Override
    public C addSection(Localizable title, DashboardWidget... widgets) {
        getComponent().addSection(title).add(widgets);
        return getConfigurator();
    }

    @Override
    public C layout(DashboardLayout layout) {
        if (layout != null) {
            getComponent().setLayout(layout);
        }
        return getConfigurator();
    }

    @Override
    public C withItemMovedListener(ComponentEventListener<Dashboard.ItemMovedEvent> listener) {
        getComponent().addItemMovedListener(listener);
        return getConfigurator();
    }

    @Override
    public C withItemResizedListener(ComponentEventListener<Dashboard.ItemResizedEvent> listener) {
        getComponent().addItemResizedListener(listener);
        return getConfigurator();
    }

    @Override
    public C withItemRemovedListener(ComponentEventListener<Dashboard.ItemRemovedEvent> listener) {
        getComponent().addItemRemovedListener(listener);
        return getConfigurator();
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }
}
