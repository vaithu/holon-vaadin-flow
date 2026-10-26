package com.holonplatform.vaadin.flow.chat.components;

import com.holonplatform.vaadin.flow.chat.ChatMessage;
import com.holonplatform.vaadin.flow.chat.ChatUser;
import com.holonplatform.vaadin.flow.chat.api.ChatService;
import com.holonplatform.vaadin.flow.chat.i18n.ChatI18N;
import com.holonplatform.vaadin.flow.chat.internal.HolonChatPersister;
import com.holonplatform.vaadin.flow.chat.internal.SignalTopics;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.shared.SharedListSignal;

import java.io.Serial;
import java.time.Instant;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Reactive shared message list backed by {@link SharedListSignal}.
 */
class SignalMessageList extends Composite<MessageList> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final ChatUser localUser;
    private final ChatService chatService;
    private final int pageSize;

    private String topicId;
    private SharedListSignal<ChatMessage> messageSignal;
    private Registration renderRegistration;
    private BiConsumer<MessageListItem, ChatUser> messageConfigurator = (item, user) -> { };

    SignalMessageList(ChatUser localUser, String topicId, ChatService chatService, int pageSize) {
        if (localUser == null) throw new IllegalArgumentException("localUser must not be null");
        this.localUser = localUser;
        this.topicId = topicId;
        this.chatService = chatService;
        this.pageSize = pageSize;
    }

    @Override
    protected void onAttach(com.vaadin.flow.component.AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        connect();
    }

    @Override
    protected void onDetach(com.vaadin.flow.component.DetachEvent detachEvent) {
        disconnect();
        super.onDetach(detachEvent);
    }

    public void setMessageConfigurator(BiConsumer<MessageListItem, ChatUser> messageConfigurator) {
        this.messageConfigurator = messageConfigurator != null ? messageConfigurator : (item, user) -> { };
        renderSnapshot();
    }

    public void setTopic(String topicId) {
        if (java.util.Objects.equals(this.topicId, topicId)) return;
        disconnect();
        this.topicId = topicId;
        if (isAttached()) {
            connect();
        }
    }

    public void appendMessage(String text) {
        if (topicId == null || text == null || text.isBlank()) return;

        Instant now = Instant.now();
        ChatMessage message = HolonChatPersister.newMessage(topicId, localUser, text, now);
        ensureSignal().insertLast(message);
        HolonChatPersister.persist(chatService, message);
    }

    private void connect() {
        if (topicId == null || topicId.isBlank()) {
            getContent().setItems();
            return;
        }
        messageSignal = ensureSignal();
        renderRegistration = Signal.effect(getContent(), this::renderTracked);
    }

    private void disconnect() {
        if (renderRegistration != null) {
            renderRegistration.remove();
            renderRegistration = null;
        }
        messageSignal = null;
    }

    private SharedListSignal<ChatMessage> ensureSignal() {
        return SignalTopics.messages(topicId, chatService, pageSize);
    }

    private void renderTracked() {
        if (messageSignal == null) {
            getContent().setItems();
            return;
        }
        List<MessageListItem> items = messageSignal.getValues().map(this::toMessageListItem).toList();
        getContent().setItems(items.toArray(MessageListItem[]::new));
    }

    private void renderSnapshot() {
        if (messageSignal == null) return;
        List<MessageListItem> items = messageSignal.peekValues().map(this::toMessageListItem).toList();
        getContent().setItems(items.toArray(MessageListItem[]::new));
    }

    private MessageListItem toMessageListItem(ChatMessage msg) {
        MessageListItem item = new MessageListItem(
                msg.getText(),
                msg.getCreatedAt(),
                msg.getAuthorName(),
                msg.getAuthorImageUrl());
        if (msg.getEditedAt() != null) {
            item.setUserAbbreviation(LocalizationProvider.localize(
                    "(edited)", ChatI18N.LIVE_CHAT_EDITED_MARKER));
        }
        ChatUser author = new ChatUser(msg.getAuthorId(), msg.getAuthorName(), msg.getAuthorImageUrl());
        messageConfigurator.accept(item, author);
        return item;
    }
}
