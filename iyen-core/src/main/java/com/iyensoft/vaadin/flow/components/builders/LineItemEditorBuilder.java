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

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;

import com.iyensoft.vaadin.flow.internal.components.builders.DefaultLineItemEditorBuilder;
import com.iyensoft.vaadin.flow.components.LineItemEditor;

/**
 * Builder to create and configure {@link LineItemEditor} components.
 *
 * <p>Extends {@link LineItemEditorConfigurator} for all LineItemEditor-specific configuration
 * methods and {@link ComponentBuilder} for the terminal {@link #build()} method, which validates
 * that a row factory and at least one column have been configured.</p>
 *
 * <p>Usage:</p>
 * <pre>{@code
 * LineItemEditor<InvoiceLine> editor = LineItemEditor.builder(InvoiceLine.class)
 *     .title("Invoice Items")
 *     .rowFactory(InvoiceLine::new)
 *     .addColumn(Column.of("description", "Description", line -> descriptionField(line)).flexGrow(2))
 *     .addColumn(Column.of("qty", "Qty", line -> qtyField(line)).width("90px"))
 *     .footer(lines -> TotalsCard.builder()
 *         .row("Total", format(total(lines)), TotalsRow.Variant.GRAND_TOTAL)
 *         .build())
 *     .build();
 * }</pre>
 *
 * <p>Instances are obtained via {@link #create(Class)}, the convenience shortcut
 * {@link LineItemEditor#builder(Class)}, or {@code Components.lineItemEditor(Class)}.</p>
 *
 * @param <T> the row bean type
 * @see LineItemEditorConfigurator
 * @see LineItemEditor
 */
public interface LineItemEditorBuilder<T> extends LineItemEditorConfigurator<T, LineItemEditorBuilder<T>>,
        ComponentBuilder<LineItemEditor<T>, LineItemEditorBuilder<T>> {

    /**
     * Create a new {@link LineItemEditorBuilder} for the given row bean type.
     *
     * @param <T> the row bean type
     * @param itemType the row bean class (not null)
     * @return a new {@link LineItemEditorBuilder}
     */
    static <T> LineItemEditorBuilder<T> create(Class<T> itemType) {
        return new DefaultLineItemEditorBuilder<>(itemType);
    }
}

