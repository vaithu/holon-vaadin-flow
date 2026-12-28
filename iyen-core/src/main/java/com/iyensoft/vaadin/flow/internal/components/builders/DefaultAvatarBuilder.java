package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.builders.AvatarBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.server.streams.DownloadHandler;

/**
 * Default {@link AvatarBuilder} implementation.
 *
 * @since 10.0.0
 */
public class DefaultAvatarBuilder extends AbstractAvatarConfigurator<AvatarBuilder>
        implements AvatarBuilder {

    private static Avatar named(String name) {
        if (name == null) {
            return new Avatar();
        }
        Avatar avatar = new Avatar(name);
        // Vaadin derives mixed-case letters from names like "Praha s.r.o."; use the framework's two upper-case initials
        if (!name.isBlank()) {
            avatar.setAbbreviation(UIUtils.initials(name));
        }
        return avatar;
    }

    public DefaultAvatarBuilder(String name) {
        super(named(name));
    }

    public DefaultAvatarBuilder(String name, String imageUrl) {
        super(named(name));
        if (imageUrl != null) {
            getComponent().setImage(imageUrl);
        }
    }

    public DefaultAvatarBuilder(String name, DownloadHandler handler) {
        super(named(name));
        if (handler != null) {
            getComponent().setImageHandler(handler);
        }
    }

    @Override
    protected AvatarBuilder getConfigurator() {
        return this;
    }

    @Override
    public Avatar build() {
        applyPostProcessors();
        return getComponent();
    }
}



