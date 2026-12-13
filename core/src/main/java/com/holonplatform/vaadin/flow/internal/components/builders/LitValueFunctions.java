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
package com.holonplatform.vaadin.flow.internal.components.builders;

import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.function.SerializableBiConsumer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;

import java.util.Map;

/**
 * Registers functions which receive a value from the client.
 */
final class LitValueFunctions {

    private LitValueFunctions() {
    }

    static <T> void register(LitRenderer<T> renderer, Map<String, SerializableBiConsumer<T, String>> functions) {
        functions.forEach((name, fn) -> renderer.withFunction(name,
                (SerializableBiConsumer<T, ArrayNode>) (item, args) -> fn.accept(item, valueOf(args))));
    }

    private static String valueOf(ArrayNode args) {
        if (args.isEmpty()) {
            return "";
        }
        JsonNode value = args.get(0);
        if (value.isNull()) {
            return "";
        }
        return value.isString() ? value.asString() : value.toString();
    }
}
