package com.iyensoft.vaadin.flow.components.collaboration;

import com.vaadin.flow.signals.shared.SharedMapSignal;
import com.vaadin.flow.signals.shared.SharedValueSignal;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Local registry for shared collaboration signals used by iyen-core.
 */
public final class SignalTopics {

    private static final ConcurrentHashMap<String, Object> SIGNALS = new ConcurrentHashMap<>();

    private SignalTopics() {
    }

    @SuppressWarnings("unchecked")
    public static <S> S get(String key, Supplier<S> factory) {
        return (S) SIGNALS.computeIfAbsent(key, ignored -> factory.get());
    }

    public static SharedMapSignal<UserInfo> presence(String topicId) {
        return get("presence:" + topicId, () -> new SharedMapSignal<>(UserInfo.class));
    }

    public static SharedMapSignal<String> invitations(String topicId) {
        return get("invite:" + topicId, () -> new SharedMapSignal<>(String.class));
    }

    public static SharedMapSignal<String> initializedFields(String topicId) {
        return get("field-init:" + topicId, () -> new SharedMapSignal<>(String.class));
    }

    /**
     * Per-topic map of property name to the display name of the user currently
     * focused on that field (absent/{@code null} when nobody else is editing
     * it). Powers the "who is editing this field" indicator.
     */
    public static SharedMapSignal<String> editingUsers(String topicId) {
        return get("field-editing:" + topicId, () -> new SharedMapSignal<>(String.class));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static SharedValueSignal<Object> fieldValue(String topicId, String propertyName, Class<?> propertyType) {
        return (SharedValueSignal<Object>) get("field:" + topicId + "#" + propertyName,
                () -> new SharedValueSignal(boxType(propertyType)));
    }

    private static Class<?> boxType(Class<?> type) {
        if (type == null || !type.isPrimitive()) return type != null ? type : Object.class;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return Object.class;
    }
}
