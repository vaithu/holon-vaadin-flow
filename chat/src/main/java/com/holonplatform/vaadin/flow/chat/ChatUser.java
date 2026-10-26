package com.holonplatform.vaadin.flow.chat;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * Minimal chat user descriptor used by the chat module.
 *
 * <p>It mirrors the small subset of Collaboration Kit's {@code UserInfo}
 * that this module historically depended on: identifier, display name,
 * and avatar image URL.
 */
public class ChatUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String image;

    public ChatUser() {
    }

    public ChatUser(String id) {
        this(id, null, null);
    }

    public ChatUser(String id, String name, String image) {
        this.id = id;
        this.name = name;
        this.image = image;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChatUser chatUser)) return false;
        return Objects.equals(id, chatUser.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "ChatUser{id='" + id + "', name='" + name + "'}";
    }
}
