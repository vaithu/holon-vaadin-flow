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
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.contextmenu.HasMenuItems;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.iyensoft.vaadin.flow.components.Components;

/**
 * The horizontal-ellipsis menu in the header of {@code EntityDetailBuilder}: the button, and the entries with an icon, a
 * label and, for an action that is hard to undo, the error colour. There is one such menu per screen, so a server-side
 * menu bar is fine; the list's row actions are rendered on the client instead, one menu per row would not be. Styled by
 * {@value #STYLESHEET}.
 */
final class EntityMenuEntries {

    /** The stylesheet of the menu, to be required by the screens that show it. */
    static final String STYLESHEET = "entity-menu.css";

    private EntityMenuEntries() {
    }

    /**
     * A tertiary button with the vertical ellipsis whose menu is built when it opens.
     *
     * @param className the CSS class of the screen that owns the menu
     * @param content   fills the menu each time it opens
     * @return the button
     */
    static Button ellipsisButton(String className, java.util.function.Consumer<ContextMenu> content) {
        Button button = Components.button().icon(LucideIcon.ELLIPSIS_VERTICAL).tertiary()
                .ariaLabel(UIUtils.translate("More actions", "entity_menu.more_actions")).build();
        button.addClassName(className);
        Components.lazyContextMenu(button, content::accept).openOnClick();
        return button;
    }

    /**
     * Adds an entry to the menu.
     *
     * @param menu        the menu or sub menu
     * @param icon        the icon of the entry, may be null
     * @param label       the label of the entry
     * @param destructive true for an action that is hard to undo
     * @param onClick     runs when the entry is chosen
     */
    static void addEntry(HasMenuItems menu, LucideIcon icon, String label, boolean destructive, Runnable onClick) {
        Span text = new Span(label);
        Component content = text;
        if (icon != null) {
            SvgIcon glyph = icon.create();
            glyph.addClassName(CssClasses.CLASS_ENTITY_MENU_ICON);
            Div row = new Div(glyph, text);
            row.addClassName(CssClasses.CLASS_ENTITY_MENU_ENTRY);
            content = row;
        }
        MenuItem entry = menu.addItem(content, e -> onClick.run());
        if (destructive) {
            entry.addClassName(CssClasses.CLASS_ENTITY_MENU_ITEM_DANGER);
        }
    }
}
