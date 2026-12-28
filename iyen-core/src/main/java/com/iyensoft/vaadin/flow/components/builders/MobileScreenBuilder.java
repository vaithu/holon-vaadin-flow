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

import java.util.function.Consumer;

import com.iyensoft.vaadin.flow.internal.components.builders.DefaultMobileScreenBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;

/**
 * Builder for one complete phone screen: the platform-tagged root, the top bar, the scrolling body, and the
 * bottom bars (tab bar, sticky actions) and floating action button.
 *
 * <pre>
 * MobileDetail.phone()
 *         .back("Customers", this::showList)
 *         .content(hero, tiles, sections)
 *         .tabBar(tabs -&gt; tabs.tab(LucideIcon.USERS, "Customers", true, null))
 *         .build();
 * </pre>
 *
 * @since 12.0.1
 *
 * @see com.iyensoft.vaadin.flow.components.MobileDetail#phone()
 */
public interface MobileScreenBuilder {

    /**
     * Drops the shell grid, border and background, for a detail embedded in a host that provides them.
     * @return this
     */
    MobileScreenBuilder embedded();

    /**
     * Sets a top bar with a back control ("‹ label" on iOS, an arrow on Android).
     * @param iosLabel the label shown next to the iOS back arrow
     * @param onBack the back action
     * @return this
     */
    MobileScreenBuilder back(String iosLabel, Runnable onBack);

    /**
     * Adds the overflow (more) control to the top bar. Requires {@link #back(String, Runnable)}.
     * @param onClick the action, may be {@code null}
     * @return this
     */
    MobileScreenBuilder more(Runnable onClick);

    /**
     * Sets a custom top bar.
     * @param topBar the top bar component (not null)
     * @return this
     */
    MobileScreenBuilder topBar(Component topBar);

    /**
     * Adds content to the scrolling body.
     * @param parts the components to add
     * @return this
     */
    MobileScreenBuilder content(Component... parts);

    /**
     * Adds a bottom tab bar.
     * @param configurer configures the {@link MobileTabBarBuilder}
     * @return this
     */
    MobileScreenBuilder tabBar(Consumer<MobileTabBarBuilder> configurer);

    /**
     * Adds a bottom bar with a secondary and a primary action.
     * @param secondary the secondary button (not null)
     * @param primary the primary button (not null)
     * @return this
     */
    MobileScreenBuilder stickyActions(Button secondary, Button primary);

    /**
     * Adds an extended floating action button. It is rendered on Android only; iOS has no such control.
     * @param label the button label
     * @param onClick the click action
     * @return this
     */
    MobileScreenBuilder fab(String label, Runnable onClick);

    /**
     * Builds the screen.
     * @return the root {@link Div}
     */
    Div build();

    /**
     * Creates a new {@link MobileScreenBuilder}.
     * @return a new builder
     */
    static MobileScreenBuilder create() {
        return new DefaultMobileScreenBuilder();
    }

}
