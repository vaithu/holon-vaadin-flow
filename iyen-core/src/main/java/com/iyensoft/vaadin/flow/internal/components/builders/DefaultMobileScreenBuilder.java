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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Platform;
import com.iyensoft.vaadin.flow.components.builders.MobileScreenBuilder;
import com.iyensoft.vaadin.flow.components.builders.MobileTabBarBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;

/**
 * Default {@link MobileScreenBuilder} implementation.
 *
 * @since 12.0.1
 */
public class DefaultMobileScreenBuilder implements MobileScreenBuilder {

    private boolean embedded;
    private String backLabel;
    private Runnable onBack;
    private boolean more;
    private Runnable onMore;
    private Component topBar;
    private final List<Component> content = new ArrayList<>();
    private Div tabBar;
    private Div sticky;
    private Button fab;

    @Override
    public MobileScreenBuilder embedded() {
        this.embedded = true;
        return this;
    }

    @Override
    public MobileScreenBuilder back(String iosLabel, Runnable onBack) {
        this.backLabel = iosLabel;
        this.onBack = onBack;
        return this;
    }

    @Override
    public MobileScreenBuilder more(Runnable onClick) {
        this.more = true;
        this.onMore = onClick;
        return this;
    }

    @Override
    public MobileScreenBuilder topBar(Component topBar) {
        this.topBar = Objects.requireNonNull(topBar, "topBar must not be null");
        return this;
    }

    @Override
    public MobileScreenBuilder content(Component... parts) {
        content.addAll(List.of(parts));
        return this;
    }

    @Override
    public MobileScreenBuilder tabBar(Consumer<MobileTabBarBuilder> configurer) {
        MobileTabBarBuilder builder = MobileDetail.tabBar();
        configurer.accept(builder);
        this.tabBar = builder.build();
        return this;
    }

    @Override
    public MobileScreenBuilder stickyActions(Button secondary, Button primary) {
        this.sticky = MobileDetail.stickyActions(secondary, primary);
        return this;
    }

    @Override
    public MobileScreenBuilder fab(String label, Runnable onClick) {
        if (MobileDetail.platform() == Platform.ANDROID) {
            this.fab = MobileDetail.fab(label, onClick);
        }
        return this;
    }

    @Override
    public Div build() {
        Div root = embedded ? MobileDetail.embedded(true) : MobileDetail.root(true);
        Div screen = MobileDetail.screen();
        Component bar = topBar;
        if (bar == null && onBack != null) {
            bar = MobileDetail.topBar(MobileDetail.backButton(backLabel, onBack),
                    more ? MobileDetail.moreButton(onMore) : null);
        }
        if (bar != null) {
            screen.add(bar);
        }
        content.forEach(screen::add);
        root.add(screen);
        if (sticky != null) {
            root.add(sticky);
        }
        if (tabBar != null) {
            root.add(tabBar);
        }
        if (fab != null) {
            root.add(fab);
        }
        return root;
    }

}
