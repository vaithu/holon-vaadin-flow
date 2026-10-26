package com.holonplatform.vaadin.flow.chat.components;

import com.holonplatform.vaadin.flow.chat.ChatMessage;
import com.holonplatform.vaadin.flow.chat.ChatUser;
import com.holonplatform.vaadin.flow.chat.api.ChatService;
import com.holonplatform.vaadin.flow.chat.builders.LiveChatBuilder;
import com.holonplatform.vaadin.flow.chat.i18n.ChatI18N;
import com.holonplatform.vaadin.flow.chat.internal.HolonChatPersister;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.avatar.AvatarGroup;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.messages.MessageInput;
import com.vaadin.flow.component.messages.MessageList;
import com.vaadin.flow.component.messages.MessageListItem;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;

import java.io.Serial;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Full-featured live chat component with lazy message loading.
 *
 * <p>Composes all chat sub-components into a single, ready-to-use widget:
 * <pre>
 * LiveChat
 * ├── [sidebar]   ChatChannelList   (optional; visible when multi-channel)
 * └── chat__panel
 *     ├── chat__header
 *     │   ├── room title (H3)
 *     │   └── ChatAvatarGroup       (who's in the room)
 *     ├── chat__messages
 *     │   ├── chat__history         (lazy older-page MessageList, hidden initially)
 *     │   ├── chat__load-more       ("Load older messages" button, hidden when no more)
 *     │   └── SignalMessageList     (live messages — last N only on initial load)
 *     ├── chat__typing
 *     │   └── TypingIndicator
 *     └── chat__input
 *         └── MessageInput
 * </pre>
 */
@StyleSheet("context://live-chat.css")
public class LiveChat extends Composite<Div> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final ChatUser localUser;

    private ChatChannelList channelList;
    private SignalMessageList messageList;
    private MessageInput messageInput;
    private TypingIndicator typingIndicator;
    private ChatAvatarGroup avatarGroup;

    private MessageList historyList;
    private Div loadMoreButton;
    private final List<MessageListItem> historyItems = new ArrayList<>();

    private static final int MAX_HISTORY_ITEMS = 500;

    private final H3 roomTitle = new H3();
    private String currentRoomId;

    private ChatService chatService;
    private int pageSize = HolonChatPersister.DEFAULT_PAGE_SIZE;
    private Instant oldestLoadedTimestamp;
    private final ValueSignal<Boolean> isLoadingHistory = new ValueSignal<>(false);

    public LiveChat(ChatUser localUser) {
        if (localUser == null) throw new IllegalArgumentException("localUser must not be null");
        this.localUser = localUser;
        getContent().addClassName("live-chat");
    }

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        if (loadMoreButton != null) {
            Signal.effect(loadMoreButton, () ->
                    loadMoreButton.getElement().setEnabled(!isLoadingHistory.get()));
        }
    }

    /**
     * Returns a fluent builder for a {@link LiveChat} component.
     *
     * @param userInfo information about the currently logged-in user (not null)
     * @return a new {@link LiveChatBuilder}
     */
    public static LiveChatBuilder builder(ChatUser userInfo) {
        return LiveChatBuilder.create(userInfo);
    }

    public void assemble(String roomId, ChatService chatService, boolean enableTyping,
                         boolean showChannels, boolean enableRoomManagement, int pageSize) {
        assemble(roomId, chatService, enableTyping, showChannels, enableRoomManagement, pageSize, false);
    }

    public void assemble(String roomId,
                         ChatService chatService,
                         boolean enableTyping,
                         boolean showChannels,
                         boolean enableRoomManagement,
                         int pageSize,
                         boolean directMessage) {

        this.currentRoomId = roomId;
        this.chatService = chatService;
        this.pageSize = pageSize;

        if (directMessage) {
            getContent().addClassName("live-chat--direct");
        }

        messageList = new SignalMessageList(localUser, roomId, chatService, pageSize);
        messageList.setMessageConfigurator((message, user) -> {
            if (user.getId().equals(localUser.getId())) {
                message.addThemeNames("live-chat-own-message");
            }
        });

        avatarGroup = new ChatAvatarGroup(localUser, roomId);
        avatarGroup.addClassName("live-chat__avatars");
        avatarGroup.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Active users in this room", ChatI18N.LIVE_CHAT_AVATARS_ARIA));

        messageInput = new MessageInput();
        messageInput.addClassName("live-chat__input");
        messageInput.addSubmitListener(event -> {
            messageList.appendMessage(event.getValue());
            if (typingIndicator != null) {
                typingIndicator.stopTyping();
            }
        });

        if (enableTyping) {
            typingIndicator = new TypingIndicator(localUser, roomId);
            messageInput.getElement().addEventListener("keydown", e -> typingIndicator.startTyping())
                    .addEventData("event.key");
            messageInput.getElement().addEventListener("blur", e -> typingIndicator.stopTyping());
        }

        historyList = new MessageList();
        historyList.addClassName("live-chat__history");
        historyList.setVisible(false);

        loadMoreButton = new Div();
        loadMoreButton.addClassName("live-chat__load-more");
        loadMoreButton.setText(LocalizationProvider.localize("Load older messages", ChatI18N.LIVE_CHAT_LOAD_OLDER));
        loadMoreButton.getElement().setAttribute("role", "button");
        loadMoreButton.getElement().setAttribute("tabindex", "0");
        loadMoreButton.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Load older messages", ChatI18N.LIVE_CHAT_LOAD_OLDER_ARIA));
        loadMoreButton.setVisible(chatService != null);
        loadMoreButton.addClickListener(e -> loadOlderMessages());

        if (showChannels && chatService != null) {
            channelList = new ChatChannelList(localUser, chatService);
            channelList.addClassName("live-chat__channels");
            if (enableRoomManagement) {
                channelList.enableRoomManagement();
            }
            channelList.addRoomSelectedListener(e -> switchRoom(e.getRoom().getId()));
            channelList.setActiveRoom(roomId);
        }

        buildLayout(enableTyping, showChannels && chatService != null);
    }

    private void buildLayout(boolean hasTyping, boolean hasChannels) {
        Div header = buildHeader();

        Div messagesWrapper = new Div(historyList, loadMoreButton, messageList);
        messagesWrapper.addClassName("live-chat__messages");
        messagesWrapper.getElement().setAttribute("role", "region");
        messagesWrapper.getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Messages for {0}", ChatI18N.LIVE_CHAT_MESSAGES_ARIA, currentRoomId));
        messagesWrapper.getElement().setAttribute("aria-live", "polite");
        messagesWrapper.getElement().setAttribute("aria-relevant", "additions");

        Div panel = new Div();
        panel.addClassName("live-chat__panel");
        panel.add(header, messagesWrapper);

        if (hasTyping) {
            Div typingWrapper = new Div(typingIndicator);
            typingWrapper.addClassName("live-chat__typing");
            panel.add(typingWrapper);
        }

        Div inputBar = new Div();
        inputBar.addClassName("live-chat__input-bar");
        inputBar.add(messageInput);
        panel.add(inputBar);

        if (hasChannels) {
            getContent().addClassName("live-chat--with-channels");
            getContent().add(channelList, panel);
        } else {
            getContent().add(panel);
        }
    }

    private Div buildHeader() {
        roomTitle.addClassName("live-chat__room-title");
        updateRoomTitleLabel();

        Div header = new Div(roomTitle, avatarGroup);
        header.addClassName("live-chat__header");
        return header;
    }

    private void updateRoomTitleLabel() {
        String prefix = LocalizationProvider.localize("# ", ChatI18N.LIVE_CHAT_ROOM_PREFIX);
        roomTitle.setText(prefix + currentRoomId);
    }

    private void loadOlderMessages() {
        if (chatService == null) return;
        if (Boolean.TRUE.equals(isLoadingHistory.peek())) return;
        isLoadingHistory.set(true);

        try {
            Instant before = oldestLoadedTimestamp != null ? oldestLoadedTimestamp : Instant.now();
            List<ChatMessage> page = chatService.findMessagesBefore(currentRoomId, before, pageSize);

            if (page.isEmpty()) {
                loadMoreButton.setVisible(false);
                return;
            }

            List<ChatMessage> chronological = new ArrayList<>(page);
            Collections.reverse(chronological);

            oldestLoadedTimestamp = chronological.getFirst().getCreatedAt();

            List<MessageListItem> newItems = chronological.stream()
                    .map(this::toHistoryItem)
                    .toList();

            historyItems.addAll(0, newItems);
            while (historyItems.size() > MAX_HISTORY_ITEMS) {
                historyItems.removeFirst();
            }

            historyList.setItems(historyItems.toArray(MessageListItem[]::new));
            historyList.setVisible(true);

            if (page.size() < pageSize) {
                loadMoreButton.setVisible(false);
            }
        } finally {
            isLoadingHistory.set(false);
        }
    }

    private MessageListItem toHistoryItem(ChatMessage msg) {
        MessageListItem item = new MessageListItem(
                msg.getText(),
                msg.getCreatedAt(),
                msg.getAuthorName(),
                msg.getAuthorImageUrl());
        if (msg.getEditedAt() != null) {
            item.setUserAbbreviation(LocalizationProvider.localize(
                    "(edited)", ChatI18N.LIVE_CHAT_EDITED_MARKER));
        }
        if (localUser.getId().equals(msg.getAuthorId())) {
            item.addThemeNames("live-chat-own-message");
        }
        return item;
    }

    /**
     * Switches the visible room to the given ID, resets history state,
     * and updates all sub-components to the new topic.
     *
     * @param newRoomId the target room ID (not null)
     */
    public void switchRoom(String newRoomId) {
        if (newRoomId.equals(currentRoomId)) return;

        currentRoomId = newRoomId;
        updateRoomTitleLabel();
        historyItems.clear();
        historyList.setItems();
        historyList.setVisible(false);
        oldestLoadedTimestamp = null;
        loadMoreButton.setVisible(chatService != null);

        avatarGroup.setTopic(newRoomId);
        messageList.setTopic(newRoomId);
        if (typingIndicator != null) {
            typingIndicator.setTopic(newRoomId);
        }

        if (channelList != null) {
            channelList.setActiveRoom(newRoomId);
        }
    }

    public String getCurrentRoomId() {
        return currentRoomId;
    }

    public MessageList getMessageList() {
        return messageList.getContent();
    }

    public MessageInput getMessageInput() {
        return messageInput;
    }

    public AvatarGroup getAvatarGroup() {
        return avatarGroup.getContent();
    }

    public TypingIndicator getTypingIndicator() {
        return typingIndicator;
    }

    public ChatChannelList getChannelList() {
        return channelList;
    }

    public MessageList getHistoryList() {
        return historyList;
    }

    public int getPageSize() {
        return pageSize;
    }
}
