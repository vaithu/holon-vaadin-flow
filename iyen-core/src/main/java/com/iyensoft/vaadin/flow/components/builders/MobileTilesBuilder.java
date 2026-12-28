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
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultMobileTilesBuilder;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Builder to create a row of equal-width quick-action tiles: icon above label on a phone, inline buttons on desktop.
 *
 * <pre>{@code
 * Div tiles = Components.mobileTiles()
 *         .tile(LucideIcon.PHONE, "Call", this::call)
 *         .tile(LucideIcon.MAIL, Localizable.of("Email", "customer.email"), this::mail)
 *         .build();
 * }</pre>
 *
 * @since 12.0.1
 *
 * @see com.iyensoft.vaadin.flow.components.MobileDetail
 */
public interface MobileTilesBuilder {

    /**
     * Adds a tile.
     * @param icon the tile icon (not null)
     * @param label the tile label (not null)
     * @param onClick the click action, may be {@code null}
     * @return this
     */
    MobileTilesBuilder tile(LucideIcon icon, String label, Runnable onClick);

    /**
     * Adds a tile with a localizable label.
     * @param icon the tile icon (not null)
     * @param label the localizable tile label (not null)
     * @param onClick the click action, may be {@code null}
     * @return this
     */
    MobileTilesBuilder tile(LucideIcon icon, Localizable label, Runnable onClick);

    /**
     * Builds the tiles container.
     * @return the tiles {@link Div}
     */
    Div build();

    /**
     * Creates a new {@link MobileTilesBuilder}.
     * @return a new builder
     */
    static MobileTilesBuilder create() {
        return new DefaultMobileTilesBuilder();
    }

}
