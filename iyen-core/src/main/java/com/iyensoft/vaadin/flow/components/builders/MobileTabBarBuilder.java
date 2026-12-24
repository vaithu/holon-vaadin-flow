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
package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultMobileTabBarBuilder;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Builder to create a bottom tab bar for standalone mobile screens. Inside an {@code AppLayout} the shell's own bar is
 * used instead.
 *
 * @since 12.0.1
 *
 * @see com.iyensoft.vaadin.flow.components.MobileDetail
 */
public interface MobileTabBarBuilder {

    /**
     * Adds a tab.
     * @param icon the tab icon (not null)
     * @param label the tab label (not null)
     * @param active whether the tab is the active one
     * @param onClick the click action, may be {@code null}
     * @return this
     */
    MobileTabBarBuilder tab(LucideIcon icon, String label, boolean active, Runnable onClick);

    /**
     * Adds a tab with a localizable label.
     * @param icon the tab icon (not null)
     * @param label the localizable tab label (not null)
     * @param active whether the tab is the active one
     * @param onClick the click action, may be {@code null}
     * @return this
     */
    MobileTabBarBuilder tab(LucideIcon icon, Localizable label, boolean active, Runnable onClick);

    /**
     * Builds the tab bar.
     * @return the tab bar {@link Div}
     */
    Div build();

    /**
     * Creates a new {@link MobileTabBarBuilder}.
     * @return a new builder
     */
    static MobileTabBarBuilder create() {
        return new DefaultMobileTabBarBuilder();
    }

}
