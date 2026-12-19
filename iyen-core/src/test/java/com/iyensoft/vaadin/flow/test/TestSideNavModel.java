package com.iyensoft.vaadin.flow.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.iyensoft.vaadin.flow.components.SideNavModel;
import org.junit.jupiter.api.Test;

class TestSideNavModel {

    @Test
    void toMenuBarPreservesNavigationHierarchy() {
        var model = SideNavModel.builder()
                .item("Home", "/home", "vaadin:home")
                .group("Reports", null, group -> group
                        .item("Monthly", "/reports/monthly", null))
                .build();

        var menuBar = model.toMenuBar();

        assertEquals(2, menuBar.getItems().size());
        assertEquals(1, menuBar.getItems().get(1).getSubMenu().getItems().size());
    }
}
