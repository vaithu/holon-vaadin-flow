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

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.builders.MobileTabBarBuilder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Default {@link MobileTabBarBuilder} implementation.
 *
 * @since 12.0.1
 */
public class DefaultMobileTabBarBuilder implements MobileTabBarBuilder {

    private final Div bar = new Div();

    /**
     * Constructor.
     */
    public DefaultMobileTabBarBuilder() {
        super();
        bar.addClassName(CssClasses.CLASS_MD_TABBAR);
    }

    @Override
    public MobileTabBarBuilder tab(LucideIcon icon, String label, boolean active, Runnable onClick) {
        Span pill = new Span(icon.create());
        pill.addClassName(CssClasses.CLASS_MD_TABBAR_ICON);
        Div tab = new Div(pill, new Span(label));
        tab.addClassName(CssClasses.CLASS_MD_TABBAR_TAB);
        if (active) {
            tab.addClassName(CssClasses.CLASS_MD_TABBAR_TAB_ON);
        }
        if (onClick != null) {
            tab.addClickListener(e -> onClick.run());
        }
        bar.add(tab);
        return this;
    }

    @Override
    public MobileTabBarBuilder tab(LucideIcon icon, Localizable label, boolean active, Runnable onClick) {
        return tab(icon, MobileDetail.text(label), active, onClick);
    }

    @Override
    public Div build() {
        return bar;
    }

}
