package com.holonplatform.vaadin.flow.chat.internal;

import com.holonplatform.vaadin.flow.chat.ChatMessage;
import com.holonplatform.vaadin.flow.chat.ChatUser;
import com.holonplatform.vaadin.flow.chat.api.ChatService;

import java.time.Instant;
import java.util.List;

/**
 * Utility methods for DB-backed chat message hydration and persistence.
 */
public final class HolonChatPersister {

    /** Default number of messages loaded on first connect. */
    public static final int DEFAULT_PAGE_SIZE = 50;

    private HolonChatPersister() {
    }

    public static List<ChatMessage> recentMessages(ChatService chatService, String roomId, int pageSize) {
        if (chatService == null) return List.of();
        return chatService.findRecentMessages(roomId, pageSize);
    }

    public static ChatMessage newMessage(String roomId, ChatUser user, String text, Instant createdAt) {
        ChatMessage entity = ChatMessage.create(
                java.util.UUID.randomUUID().toString(),
                roomId,
                user.getId(),
                user.getName() != null && !user.getName().isBlank() ? user.getName() : user.getId(),
                text);
        entity.setAuthorImageUrl(user.getImage());
        entity.setCreatedAt(createdAt);
        return entity;
    }

    public static void persist(ChatService chatService, ChatMessage message) {
        if (chatService != null && message != null) {
            chatService.saveMessage(message);
        }
    }
}
