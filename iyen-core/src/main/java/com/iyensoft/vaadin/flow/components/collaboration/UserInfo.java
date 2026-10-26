package com.iyensoft.vaadin.flow.components.collaboration;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * Minimal user descriptor for collaboration-aware iyen-core components.
 */
public class UserInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String image;

    public UserInfo() {
    }

    public UserInfo(String id) {
        this(id, null, null);
    }

    public UserInfo(String id, String name, String image) {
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
        if (!(o instanceof UserInfo userInfo)) return false;
        return Objects.equals(id, userInfo.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
