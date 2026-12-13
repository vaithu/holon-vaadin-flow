package com.iyensoft.vaadin.flow.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.iyensoft.vaadin.flow.components.NavModel;

class TestNavModel {

    @Test
    void toMenuBarPreservesNavigationHierarchy() {
        var model = NavModel.builder()
                .item("Home", "/home", "vaadin:home")
                .group("Reports", null, group -> group
                        .item("Monthly", "/reports/monthly", null))
                .build();

        var menuBar = model.toMenuBar();

        assertEquals(2, menuBar.getItems().size());
        assertEquals(1, menuBar.getItems().get(1).getSubMenu().getItems().size());
    }
}
