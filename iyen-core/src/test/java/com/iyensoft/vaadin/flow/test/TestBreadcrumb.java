/*
 * Copyright 2016-2024 Axioma srl.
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
package com.iyensoft.vaadin.flow.test;

import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests covering usage of the standard Vaadin {@link Breadcrumbs} / {@link BreadcrumbsItem}
 * components as used throughout the iyen-core builders (replacing the former custom
 * {@code Breadcrumb} component family).
 */
class TestBreadcrumb {

    @Test
    void manualMode_add_appendsItems() {
        Breadcrumbs bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
        bc.add(new BreadcrumbsItem("Home", "/"));
        bc.add(new BreadcrumbsItem("Current"));

        assertEquals(2, bc.getComponentCount());
    }

    @Test
    void manualMode_removeAll_clearsItems() {
        Breadcrumbs bc = new Breadcrumbs(Breadcrumbs.Mode.MANUAL);
        bc.add(new BreadcrumbsItem("Home", "/"), new BreadcrumbsItem("Current"));

        bc.removeAll();

        assertEquals(0, bc.getComponentCount());
    }

    @Test
    void routerMode_add_throwsIllegalState() {
        Breadcrumbs bc = new Breadcrumbs();
        assertThrows(IllegalStateException.class, () -> bc.add(new BreadcrumbsItem("Home", "/")));
    }

    @Test
    void item_withoutPath_isCurrentPage() {
        BreadcrumbsItem item = new BreadcrumbsItem("Current");
        assertEquals("Current", item.getText());
    }

    @Test
    void item_withPath_hasPath() {
        BreadcrumbsItem item = new BreadcrumbsItem("Home", "/home");
        assertEquals("/home", item.getPath());
    }
}

