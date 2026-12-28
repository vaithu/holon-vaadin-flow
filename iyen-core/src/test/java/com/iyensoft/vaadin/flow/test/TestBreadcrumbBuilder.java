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


import com.iyensoft.vaadin.flow.components.builders.BreadcrumbBuilder;
import com.iyensoft.vaadin.flow.components.Components;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestBreadcrumbBuilder {

    @Test
    void breadcrumbBuilder_chainedTypedItems_areAddedInOrder() {
        Breadcrumbs breadcrumb = Components.breadcrumb()
                .item("Home", "/home")
                .item("Components", "/components")
                .page("Breadcrumb")
                .build();

        assertEquals(3, breadcrumb.getComponentCount());
        assertEquals("Breadcrumb", breadcrumb.getComponentAt(2).getText());
    }

    @Test
    void breadcrumbBuilder_clearsExistingItems() {
        Breadcrumbs breadcrumb = BreadcrumbBuilder.create()
                .add(new BreadcrumbsItem("Home", "/home"))
                .clear()
                .page("Current")
                .build();

        assertEquals(1, breadcrumb.getComponentCount());
        assertTrue(breadcrumb.getComponentAt(0).getText().contains("Current"));
    }
}


