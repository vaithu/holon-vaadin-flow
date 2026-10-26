package com.holonplatform.vaadin.flow.chat.components;

import com.holonplatform.vaadin.flow.chat.ChatMessage;
import com.holonplatform.vaadin.flow.chat.ChatRoom;
import com.holonplatform.vaadin.flow.chat.ChatUser;
import com.holonplatform.vaadin.flow.chat.api.ChatService;
import com.holonplatform.vaadin.flow.chat.i18n.ChatI18N;
import com.holonplatform.vaadin.flow.chat.internal.HolonChatPersister;
import com.holonplatform.vaadin.flow.chat.internal.SignalTopics;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.local.ValueSignal;
import com.vaadin.flow.signals.shared.SharedListSignal;

import java.io.Serial;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sidebar channel list for the Live Chat.
 *
 * <h3>Lazy loading strategy</h3>
 * <ul>
 *   <li><strong>Initial unread counts</strong> are computed once from the DB
 *       (snapshot via {@link ChatService#countMessagesSince}) when the sidebar loads.</li>
 *   <li><strong>Active room</strong> — one shared-message effect watches only
 *       the currently visible room.</li>
 *   <li>On {@link #setActiveRoom} the unread count for that room is reset and
 *       {@link ChatService#markAsRead} is persisted.</li>
 * </ul>
 */
@StyleSheet("context://chat-channel-list.css")
public class ChatChannelList extends Composite<Div> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final ChatUser localUser;
    private final ChatService chatService;

    private Registration activeRoomRegistration;
    private int activeRoomMessageCount = -1;

    private final ValueSignal<String> activeRoomSignal = new ValueSignal<>(null);
    private final Map<String, RoomRow> roomRows = new ConcurrentHashMap<>();
    private boolean managementEnabled;

    public ChatChannelList(ChatUser localUser, ChatService chatService) {
        if (localUser == null) throw new IllegalArgumentException("localUser must not be null");
        if (chatService == null) throw new IllegalArgumentException("chatService must not be null");
        this.localUser = localUser;
        this.chatService = chatService;
        getContent().addClassName("chat-channel-list");
        getContent().getElement().setAttribute("role", "navigation");
        getContent().getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Channels", ChatI18N.CHANNEL_LIST_ARIA));
    }

    @Override
    protected void onAttach(com.vaadin.flow.component.AttachEvent event) {
        super.onAttach(event);
        loadRooms();
    }

    @Override
    protected void onDetach(com.vaadin.flow.component.DetachEvent event) {
        closeActiveWatcher();
        super.onDetach(event);
    }

    /** Reloads the room list from the DB and rebuilds rows. */
    public void refresh() {
        loadRooms();
    }

    /**
     * Enables the Create + Browse management buttons in the sidebar header.
     * Must be called before the component is attached.
     */
    public void enableRoomManagement() {
        this.managementEnabled = true;
    }

    /**
     * Marks the given room as active: clears its unread badge, persists a read
     * receipt, and opens a live shared-message watcher for that room.
     */
    public void setActiveRoom(String roomId) {
        activeRoomSignal.set(roomId);

        RoomRow row = roomRows.get(roomId);
        if (row != null) {
            row.unreadSignal.set(0);
        }

        chatService.markAsRead(localUser.getId(), roomId);

        closeActiveWatcher();
        openActiveRoomWatcher(roomId);
    }

    @SuppressWarnings("UnusedReturnValue")
    public Registration addRoomSelectedListener(ComponentEventListener<RoomSelectedEvent> listener) {
        return addListener(RoomSelectedEvent.class, listener);
    }

    @SuppressWarnings("deprecation")
    private void loadRooms() {
        closeActiveWatcher();
        roomRows.clear();
        getContent().removeAll();
        getContent().add(buildListHeader());

        List<ChatRoom> channels;
        try {
            channels = chatService.findJoinedRooms(localUser.getId());
        } catch (UnsupportedOperationException ignored) {
            channels = chatService.findAllChannels();
        }

        for (ChatRoom room : channels) {
            int unread = computeSnapshotUnread(room.getId());
            RoomRow roomRow = new RoomRow(room, unread, activeRoomSignal);
            roomRow.addClickListener(e -> onRoomClicked(room));
            roomRows.put(room.getId(), roomRow);
            getContent().add(roomRow);
        }

        String currentActive = activeRoomSignal.peek();
        if (currentActive != null) {
            RoomRow active = roomRows.get(currentActive);
            if (active != null) {
                active.unreadSignal.set(0);
            }
            openActiveRoomWatcher(currentActive);
        }
    }

    private Div buildListHeader() {
        Span label = new Span(LocalizationProvider.localize("Channels", ChatI18N.CHANNEL_LIST_HEADER));
        label.addClassName("chat-channel-list__header-label");

        Div header = new Div(label);
        header.addClassName("chat-channel-list__header");

        if (managementEnabled) {
            Span createBtn = new Span("+");
            createBtn.addClassName("chat-channel-list__header-btn");
            createBtn.addClassName("chat-channel-list__header-btn--create");
            String createTooltip = LocalizationProvider.localize(
                    "Create channel or group", ChatI18N.CHANNEL_LIST_CREATE_TOOLTIP);
            createBtn.getElement().setAttribute("title", createTooltip);
            createBtn.getElement().setAttribute("aria-label", createTooltip);
            createBtn.getElement().setAttribute("role", "button");
            createBtn.getElement().setAttribute("tabindex", "0");
            createBtn.addClickListener(e ->
                    new CreateRoomDialog(chatService, localUser.getId())
                            .onCreated(room -> {
                                loadRooms();
                                setActiveRoom(room.getId());
                            })
                            .open());

            Span browseBtn = new Span("\u2295");
            browseBtn.addClassName("chat-channel-list__header-btn");
            browseBtn.addClassName("chat-channel-list__header-btn--browse");
            String browseTooltip = LocalizationProvider.localize(
                    "Browse & join rooms", ChatI18N.CHANNEL_LIST_BROWSE_TOOLTIP);
            browseBtn.getElement().setAttribute("title", browseTooltip);
            browseBtn.getElement().setAttribute("aria-label", browseTooltip);
            browseBtn.getElement().setAttribute("role", "button");
            browseBtn.getElement().setAttribute("tabindex", "0");
            browseBtn.addClickListener(e ->
                    new BrowseRoomsDialog(chatService, localUser.getId())
                            .onMembershipChanged(roomId -> loadRooms())
                            .open());

            header.add(createBtn, browseBtn);
        }
        return header;
    }

    private int computeSnapshotUnread(String roomId) {
        return chatService.findReadReceipt(localUser.getId(), roomId)
                .map(receipt -> (int) chatService.countMessagesSince(roomId, receipt.getLastReadAt()))
                .orElseGet(() -> (int) chatService.countMessagesSince(roomId, Instant.EPOCH));
    }

    private void openActiveRoomWatcher(String roomId) {
        SharedListSignal<ChatMessage> activeRoomMessages =
                SignalTopics.messages(roomId, chatService, HolonChatPersister.DEFAULT_PAGE_SIZE);
        activeRoomMessageCount = -1;
        activeRoomRegistration = Signal.effect(this, () -> {
            List<ChatMessage> messages = activeRoomMessages.getValues().toList();
            int currentSize = messages.size();
            if (activeRoomMessageCount >= 0 && currentSize > activeRoomMessageCount) {
                List<ChatMessage> appended = messages.subList(activeRoomMessageCount, currentSize);
                boolean foreignMessage = appended.stream()
                        .anyMatch(message -> !localUser.getId().equals(message.getAuthorId()));
                if (foreignMessage) {
                    roomRows.forEach((rid, row) -> {
                        if (!rid.equals(roomId)) {
                            row.incrementUnread();
                        }
                    });
                }
            }
            activeRoomMessageCount = currentSize;
        });
    }

    private void closeActiveWatcher() {
        if (activeRoomRegistration != null) {
            activeRoomRegistration.remove();
            activeRoomRegistration = null;
        }
        activeRoomMessageCount = -1;
    }

    private void onRoomClicked(ChatRoom room) {
        setActiveRoom(room.getId());
        fireEvent(new RoomSelectedEvent(this, false, room));
    }

    static class RoomRow extends Div {

        @Serial
        private static final long serialVersionUID = 1L;

        final ValueSignal<Integer> unreadSignal;

        private final Span badge;

        RoomRow(ChatRoom room, int initialUnread, ValueSignal<String> activeRoomSignal) {
            addClassName("chat-channel-list__item");
            getElement().setAttribute("role", "listitem");
            getElement().setAttribute("tabindex", "0");

            boolean isDirect = room.getType() == ChatRoom.Type.DIRECT;
            Span icon = new Span(isDirect ? "@" : "#");
            icon.addClassName("chat-channel-list__icon");
            icon.getElement().setAttribute("aria-hidden", "true");

            Span name = new Span(room.getName());
            name.addClassName("chat-channel-list__name");

            String rowAriaLabel = isDirect
                    ? LocalizationProvider.localize("@ {0} direct message",
                    ChatI18N.CHANNEL_LIST_DIRECT_ARIA, room.getName())
                    : LocalizationProvider.localize("# {0} channel",
                    ChatI18N.CHANNEL_LIST_CHANNEL_ARIA, room.getName());
            getElement().setAttribute("aria-label", rowAriaLabel);

            badge = new Span();
            badge.addClassName("chat-channel-list__badge");
            badge.getElement().setAttribute("theme", "badge contrast pill small");
            add(icon, name, badge);

            unreadSignal = new ValueSignal<>(initialUnread);

            Signal.effect(this, () -> {
                int count = unreadSignal.get();
                badge.setVisible(count > 0);
                String countText = count > 99 ? "99+" : String.valueOf(count);
                badge.setText(countText);
                if (count > 0) {
                    badge.getElement().setAttribute("aria-label",
                            LocalizationProvider.localize("{0} unread messages",
                                    ChatI18N.CHANNEL_LIST_UNREAD_ARIA, count));
                } else {
                    badge.getElement().removeAttribute("aria-label");
                }
            });

            Signal.effect(this, () -> {
                boolean active = room.getId().equals(activeRoomSignal.get());
                if (active) {
                    addClassName("chat-channel-list__item--active");
                    getElement().setAttribute("aria-current", "page");
                } else {
                    removeClassName("chat-channel-list__item--active");
                    getElement().removeAttribute("aria-current");
                }
            });
        }

        void incrementUnread() {
            unreadSignal.set(unreadSignal.peek() + 1);
        }
    }

    public static class RoomSelectedEvent extends ComponentEvent<ChatChannelList> {

        @Serial
        private static final long serialVersionUID = 1L;

        private final ChatRoom room;

        RoomSelectedEvent(ChatChannelList source, boolean fromClient, ChatRoom room) {
            super(source, fromClient);
            this.room = room;
        }

        public ChatRoom getRoom() {
            return room;
        }
    }
}
