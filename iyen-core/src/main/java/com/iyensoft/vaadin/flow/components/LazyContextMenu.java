package com.iyensoft.vaadin.flow.components;

import java.util.Objects;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.function.SerializableConsumer;

import tools.jackson.databind.node.ObjectNode;

/**
 * A {@link ContextMenu} whose items are created when the menu opens, not when it is declared.
 * <p>
 * A {@code ContextMenu} keeps every item as a server-side component for as long as the UI lives, and a menu is
 * usually opened rarely, so a shell with a few menus (notifications, language, user) pays that cost for every user
 * even though most never open them. Here the items are built from the {@code content} callback each time the menu is
 * about to open, and the previous ones are dropped, so a menu that is never opened holds no items.
 * <pre>{@code
 * Components.lazyContextMenu(button, menu -> {
 *     menu.addItem("Profile", e -> showProfile());
 *     menu.addItem("Sign out", e -> signOut());
 * }).openOnClick();
 * }</pre>
 * Keep the callback cheap and free of state that must survive between openings: it runs on every open.
 *
 * @since 12.0.1
 */
public class LazyContextMenu extends ContextMenu {

    private static final long serialVersionUID = 1L;

    private final SerializableConsumer<ContextMenu> content;

    /**
     * Creates a lazy context menu bound to a target.
     * @param target  the component that opens the menu (not null)
     * @param content fills the menu; called every time the menu is about to open (not null)
     */
    public LazyContextMenu(Component target, SerializableConsumer<ContextMenu> content) {
        super(Objects.requireNonNull(target, "target must not be null"));
        this.content = Objects.requireNonNull(content, "content must not be null");
    }

    /**
     * Opens the menu on a left click (or tap) of the target, as an app bar button does, instead of on a right click
     * or long press.
     * @return this
     */
    public LazyContextMenu openOnClick() {
        setOpenOnClick(true);
        return this;
    }

    @Override
    protected boolean onBeforeOpenMenu(ObjectNode eventDetail) {
        removeAll();
        content.accept(this);
        return super.onBeforeOpenMenu(eventDetail);
    }

}
