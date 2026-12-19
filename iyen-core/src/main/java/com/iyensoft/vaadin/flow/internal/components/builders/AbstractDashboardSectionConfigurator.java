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

import java.util.Optional;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.components.builders.DashboardSectionConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;

/**
 * Base {@link DashboardSectionConfigurator} implementation delegating to the wrapped
 * {@link DashboardSection}.
 *
 * @param <C> concrete configurator type
 */
public abstract class AbstractDashboardSectionConfigurator<C extends DashboardSectionConfigurator<C>>
        extends AbstractComponentConfigurator<DashboardSection, C>
        implements DashboardSectionConfigurator<C> {

    public AbstractDashboardSectionConfigurator(DashboardSection component) {
        super(component);
    }

    @Override
    public C title(String title) {
        getComponent().setHeaderTitle(title);
        return getConfigurator();
    }

    @Override
    public C title(Localizable title) {
        getComponent().setHeaderTitle(title);
        return getConfigurator();
    }

    @Override
    public C headerContent(Component... components) {
        getComponent().setHeaderContent(components);
        return getConfigurator();
    }

    @Override
    public C add(DashboardWidget... widgets) {
        getComponent().add(widgets);
        return getConfigurator();
    }

    @Override
    public C itemKey(String itemKey) {
        getComponent().setItemKey(itemKey);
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
