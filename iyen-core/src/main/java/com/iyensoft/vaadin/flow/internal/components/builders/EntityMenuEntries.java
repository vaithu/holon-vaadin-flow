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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;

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
     * A menu bar whose only button is the horizontal ellipsis.
     *
     * @param className the CSS class of the screen that owns the menu
     * @param ellipsis  receives the button, whose sub menu takes the entries
     * @return the menu bar
     */
    static MenuBar ellipsisBar(String className, java.util.function.Consumer<MenuItem> ellipsis) {
        MenuBar bar = new MenuBar();
        bar.addThemeVariants(MenuBarVariant.TERTIARY);
        bar.addClassName(className);
        MenuItem button = bar.addItem(LucideIcon.ELLIPSIS.create());
        button.getElement().setAttribute("aria-label",
                com.iyensoft.vaadin.flow.components.utils.UIUtils.translate("More actions", "entity_menu.more_actions"));
        ellipsis.accept(button);
        return bar;
    }

    /**
     * Adds an entry to the sub menu.
     *
     * @param menu        the sub menu of the ellipsis button
     * @param icon        the icon of the entry, may be null
     * @param label       the label of the entry
     * @param destructive true for an action that is hard to undo
     * @param onClick     runs when the entry is chosen
     */
    static void addEntry(SubMenu menu, LucideIcon icon, String label, boolean destructive, Runnable onClick) {
        Span text = new Span(label);
        Component content = text;
        if (icon != null) {
            SvgIcon glyph = icon.create();
            glyph.addClassName("entity-menu__icon");
            Div row = new Div(glyph, text);
            row.addClassName("entity-menu__entry");
            content = row;
        }
        MenuItem entry = menu.addItem(content, e -> onClick.run());
        if (destructive) {
            entry.addClassName("entity-menu__item--danger");
        }
    }
}
