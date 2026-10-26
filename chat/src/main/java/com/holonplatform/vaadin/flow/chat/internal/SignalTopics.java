package com.holonplatform.vaadin.flow.chat.internal;

import com.holonplatform.vaadin.flow.chat.ChatMessage;
import com.holonplatform.vaadin.flow.chat.ChatUser;
import com.holonplatform.vaadin.flow.chat.api.ChatService;
import com.vaadin.flow.signals.shared.SharedListSignal;
import com.vaadin.flow.signals.shared.SharedMapSignal;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Lazily-created shared signal registry for chat topics.
 *
 * <p>The default Vaadin shared-signal constructors are single-JVM, which
 * matches the repository's previous Collaboration Kit local-backend setup.
 */
public final class SignalTopics {

    private static final ConcurrentHashMap<String, Object> SIGNALS = new ConcurrentHashMap<>();

    private SignalTopics() {
    }

    @SuppressWarnings("unchecked")
    public static <S> S get(String key, Supplier<S> factory) {
        return (S) SIGNALS.computeIfAbsent(key, ignored -> factory.get());
    }

    public static SharedMapSignal<ChatUser> presence(String roomId) {
        return get("presence:" + roomId, () -> new SharedMapSignal<>(ChatUser.class));
    }

    public static SharedMapSignal<java.time.Instant> typing(String roomId) {
        return get("typing:" + roomId, () -> new SharedMapSignal<>(java.time.Instant.class));
    }

    public static SharedMapSignal<String> typingNames(String roomId) {
        return get("typing-names:" + roomId, () -> new SharedMapSignal<>(String.class));
    }

    public static SharedListSignal<ChatMessage> messages(String roomId, ChatService chatService, int pageSize) {
        return get("messages:" + roomId, () -> createMessages(roomId, chatService, pageSize));
    }

    private static SharedListSignal<ChatMessage> createMessages(String roomId, ChatService chatService, int pageSize) {
        SharedListSignal<ChatMessage> signal = new SharedListSignal<>(ChatMessage.class);
        if (chatService != null) {
            List<ChatMessage> recent = chatService.findRecentMessages(roomId, pageSize);
            if (!recent.isEmpty()) {
                signal.insertAllLast(recent);
            }
        }
        return signal;
    }
}
