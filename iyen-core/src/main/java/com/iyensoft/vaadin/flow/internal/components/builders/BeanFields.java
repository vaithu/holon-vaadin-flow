/*
 * Copyright 2016-2026 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.iyensoft.vaadin.flow.internal.components.builders;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Reads the shape of an entity bean (declaration order, identifier, system columns) so the entity builders can
 * default what the declaration omits.
 */
final class BeanFields {

    private BeanFields() {
    }

    /** @return the instance fields in declaration order */
    static List<Field> declared(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            if (!Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                fields.add(f);
            }
        }
        return fields;
    }

    /** @return the identifier field: annotated {@code @Id} or {@code @Identifier}, else one named {@code id} */
    static Field key(Class<?> type) {
        List<Field> fields = declared(type);
        return fields.stream().filter(f -> hasAnnotation(f, "Id", "Identifier")).findFirst()
                .orElse(fields.stream().filter(f -> "id".equals(f.getName())).findFirst().orElse(null));
    }

    /** @return the fields a user fills in: not the identifier, version, transient or audit columns */
    static List<Field> editable(Class<?> type) {
        Field key = key(type);
        return declared(type).stream().filter(f -> (key == null || !f.getName().equals(key.getName()))
                && !hasAnnotation(f, "Version", "Transient")
                && !f.getName().matches("(created|updated|modified)(Date|At|By|Time|On)?")).toList();
    }

    /** @return a column or label caption from a property name, e.g. {@code createdDate} to {@code Created date} */
    static String humanize(String property) {
        String spaced = property.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase();
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    /** @return the value of a bean property, read through its getter */
    static Object read(Object bean, String property) {
        try {
            return new java.beans.PropertyDescriptor(property, bean.getClass()).getReadMethod().invoke(bean);
        } catch (java.beans.IntrospectionException | ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read " + property + " of " + bean.getClass().getName(), e);
        }
    }

    /** @return display text: Yes/No for booleans, two decimals for money-like numbers, a date for instants */
    static String format(Object value) {
        if (value == null) {
            return "—";
        }
        if (value instanceof Boolean b) {
            return b ? "Yes" : "No";
        }
        if (value instanceof java.math.BigDecimal d) {
            return String.format("%,.2f", d);
        }
        if (value instanceof java.time.Instant i) {
            return java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                    .withZone(java.time.ZoneId.systemDefault()).format(i);
        }
        return String.valueOf(value);
    }

    /** @return the field that names an entity: {@code name}, else the first text field */
    static Field titleField(Class<?> type) {
        List<Field> texts = editable(type).stream().filter(f -> f.getType() == String.class).toList();
        return texts.stream().filter(f -> "name".equals(f.getName())).findFirst()
                .orElse(texts.isEmpty() ? null : texts.get(0));
    }

    private static boolean hasAnnotation(Field f, String... simpleNames) {
        List<String> names = Arrays.asList(simpleNames);
        return Arrays.stream(f.getAnnotations()).anyMatch(a -> names.contains(a.annotationType().getSimpleName()));
    }
}
