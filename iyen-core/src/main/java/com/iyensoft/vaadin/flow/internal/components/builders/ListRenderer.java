package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;

/**
 * How an entity list is laid out on one kind of device. A list is rendered by exactly one renderer, chosen once by
 * the view mode; a new device kind is a new implementation and no change to the existing ones.
 */
interface ListRenderer {

    ListRenderer DESKTOP = new DesktopListRenderer();

    ListRenderer PHONE = new PhoneListRenderer();

    Component render(ListScreen screen);

    /**
     * The parts a renderer may place. A part is null when the declaration has none.
     */
    interface ListScreen {

        Component header();

        Component top();

        Component statistics();

        Component chips();

        Component caption();

        Component table();

        Component createButton();

        boolean media();

        void markPhonePage(Div page);
    }

    final class DesktopListRenderer implements ListRenderer {

        @Override
        public Component render(ListScreen screen) {
            Div page = new Div();
            page.addClassName(CssClasses.CLASS_ENTITY_LIST);
            if (!DefaultEntityListBuilder.skip("header")) {
                add(page, screen.header());
            }
            add(page, screen.top());
            if (!DefaultEntityListBuilder.skip("stats")) {
                add(page, screen.statistics());
            }
            if (!DefaultEntityListBuilder.skip("chips")) {
                add(page, screen.chips());
            }
            if (!DefaultEntityListBuilder.skip("table")) {
                add(page, screen.table());
            }
            return page;
        }
    }

    final class PhoneListRenderer implements ListRenderer {

        @Override
        public Component render(ListScreen screen) {
            Div page = new Div();
            screen.markPhonePage(page);
            page.addClassName(CssClasses.CLASS_ENTITY_LIST);
            if (screen.media()) {
                page.addClassName(CssClasses.CLASS_ENTITY_LIST_MEDIA);
            }
            if (!DefaultEntityListBuilder.skip("header")) {
                add(page, screen.header());
            }
            add(page, screen.top());
            add(page, screen.statistics());
            if (!DefaultEntityListBuilder.skip("chips")) {
                add(page, screen.chips());
            }
            add(page, screen.caption());
            add(page, screen.table());
            add(page, screen.createButton());
            return page;
        }
    }

    private static void add(Div page, Component part) {
        if (part != null) {
            page.add(part);
        }
    }
}
