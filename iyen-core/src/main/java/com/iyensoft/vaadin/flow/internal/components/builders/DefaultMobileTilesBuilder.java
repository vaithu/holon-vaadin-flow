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
import com.iyensoft.vaadin.flow.components.builders.MobileTilesBuilder;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.Icon;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Default {@link MobileTilesBuilder} implementation.
 *
 * @since 12.0.1
 */
public class DefaultMobileTilesBuilder implements MobileTilesBuilder {

    private final Div tiles = new Div();

    /**
     * Constructor.
     */
    public DefaultMobileTilesBuilder() {
        super();
        tiles.addClassName(CssClasses.CLASS_MD_TILES);
    }

    @Override
    public MobileTilesBuilder tile(LucideIcon icon, String label, Runnable onClick) {
        Button button = new Button(label, icon.create());
        button.addClassName(CssClasses.CLASS_MD_TILE);
        if (onClick != null) {
            button.addClickListener(e -> onClick.run());
        }
        tiles.add(button);
        return this;
    }

    @Override
    public MobileTilesBuilder tile(LucideIcon icon, Localizable label, Runnable onClick) {
        return tile(icon, MobileDetail.text(label), onClick);
    }

    @Override
    public Div build() {
        return tiles;
    }

}
