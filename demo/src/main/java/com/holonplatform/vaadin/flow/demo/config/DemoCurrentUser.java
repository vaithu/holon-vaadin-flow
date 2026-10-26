package com.holonplatform.vaadin.flow.demo.config;

import com.vaadin.flow.server.VaadinSession;

/**
 * Who is "me" in the workflow demo.
 *
 * <p>The original example resolved the user from Spring Security; the demo
 * application has no authentication, so the identity is kept in the Vaadin
 * session and can be switched from the toolbar of every workflow view. That
 * makes the two-stage approval flow walkable by a single person: raise an order
 * as {@code alice}, approve it as {@code manager}, then as {@code director}.
 */
public final class DemoCurrentUser {

    private static final String ATTRIBUTE = DemoCurrentUser.class.getName();
    private static final String DEFAULT_USER = "alice";

    private DemoCurrentUser() {
    }

    /** The user the current Vaadin session is acting as. */
    public static String username() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return DEFAULT_USER;
        }
        Object value = session.getAttribute(ATTRIBUTE);
        return value instanceof String user ? user : DEFAULT_USER;
    }

    /** Switches the current Vaadin session to act as {@code username}. */
    public static void setUsername(String username) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(ATTRIBUTE, username);
        }
    }
}
