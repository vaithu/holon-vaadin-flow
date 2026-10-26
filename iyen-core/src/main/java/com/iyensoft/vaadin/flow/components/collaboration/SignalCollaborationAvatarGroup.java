package com.iyensoft.vaadin.flow.components.collaboration;

import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.avatar.AvatarGroup;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.signals.Signal;
import com.vaadin.flow.signals.shared.SharedMapSignal;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shared-presence avatar group backed by Vaadin Signals.
 */
public class SignalCollaborationAvatarGroup extends Composite<AvatarGroup> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final UserInfo localUser;

    private String topicId;
    private SharedMapSignal<UserInfo> presenceSignal;
    private Registration renderRegistration;

    public SignalCollaborationAvatarGroup(UserInfo localUser, String topicId) {
        if (localUser == null) throw new IllegalArgumentException("localUser must not be null");
        this.localUser = localUser;
        this.topicId = topicId;
    }

    @Override
    protected void onAttach(com.vaadin.flow.component.AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        connect();
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        disconnect();
        super.onDetach(detachEvent);
    }

    public void setTopic(String topicId) {
        if (java.util.Objects.equals(this.topicId, topicId)) return;
        disconnect();
        this.topicId = topicId;
        if (isAttached()) {
            connect();
        }
    }

    public AvatarGroup avatarGroup() {
        return getContent();
    }

    private void connect() {
        if (topicId == null || topicId.isBlank()) {
            getContent().setItems();
            return;
        }
        presenceSignal = SignalTopics.presence(topicId);
        presenceSignal.put(localUser.getId(), copy(localUser));
        renderRegistration = Signal.effect(getContent(), () -> {
            List<AvatarGroup.AvatarGroupItem> items = new ArrayList<>();
            presenceSignal.get().values().stream()
                    .map(Signal::get)
                    .filter(java.util.Objects::nonNull)
                    .sorted(Comparator.comparing(SignalCollaborationAvatarGroup::displayName, String.CASE_INSENSITIVE_ORDER))
                    .forEach(user -> {
                        AvatarGroup.AvatarGroupItem item = new AvatarGroup.AvatarGroupItem(displayName(user));
                        if (user.getImage() != null && !user.getImage().isBlank()) {
                            item.setImage(user.getImage());
                        }
                        items.add(item);
                    });
            getContent().setItems(items.toArray(AvatarGroup.AvatarGroupItem[]::new));
        });
    }

    private void disconnect() {
        if (renderRegistration != null) {
            renderRegistration.remove();
            renderRegistration = null;
        }
        if (presenceSignal != null) {
            presenceSignal.remove(localUser.getId());
            presenceSignal = null;
        }
    }

    private static String displayName(UserInfo user) {
        return user.getName() != null && !user.getName().isBlank() ? user.getName() : user.getId();
    }

    private static UserInfo copy(UserInfo user) {
        return new UserInfo(user.getId(), user.getName(), user.getImage());
    }
}
