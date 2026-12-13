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
package com.holonplatform.vaadin.flow.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.data.provider.KeyMapper;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.renderer.Rendering;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.util.Objects;

/**
 * Shows a {@link LitRenderer} for a single item as an ordinary component, which can be added to any
 * layout.
 *
 * <pre>{@code
 * LitView<Order> view = new LitView<>(renderer, order);
 * add(view);
 * view.setItem(updatedOrder); // also call this after changing the item
 * }</pre>
 *
 * <p>Functions registered on the renderer receive the current item.
 *
 * @param <T> the item type
 * @since 12.0.1
 */
@Tag("div")
public class LitView<T> extends Component implements HasSize, HasStyle {

    private final KeyMapper<T> keyMapper = new KeyMapper<>();
    private final Rendering<T> rendering;
    private T item;

    public LitView(LitRenderer<T> renderer) {
        Objects.requireNonNull(renderer, "Renderer must be not null");
        this.rendering = renderer.render(getElement(), keyMapper);
        // Registered after the renderer's own attach listener, so it runs after it
        getElement().addAttachListener(e -> draw());
    }

    public LitView(LitRenderer<T> renderer, T item) {
        this(renderer);
        setItem(item);
    }

    public T getItem() {
        return item;
    }

    /**
     * Set the item to show and draw it again.
     *
     * @param item the item, or {@code null} to show nothing
     */
    public void setItem(T item) {
        this.item = item;
        keyMapper.removeAll();
        if (getElement().getNode().isAttached()) {
            draw();
        }
    }

    private void draw() {
        if (item == null) {
            getElement().executeJs("this.style.visibility = 'hidden'");
            return;
        }
        ObjectNode json = JsonNodeFactory.instance.objectNode();
        json.put("key", keyMapper.key(item));
        rendering.getDataGenerator().ifPresent(g -> g.generateData(item, json));
        getElement().executeJs("this.style.visibility = ''; const data = $0; "
                + "queueMicrotask(() => this.renderer(this, this, { item: data, index: 0 }))", json);
    }
}
