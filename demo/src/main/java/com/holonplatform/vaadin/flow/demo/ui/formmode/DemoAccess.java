package com.holonplatform.vaadin.flow.demo.ui.formmode;

import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.DivBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.server.VaadinSession;

/**
 * Shows the application-wide {@link AccessPolicy}: it is installed once ({@link #install()}), and the contacts
 * screens, the sheet and the save all follow it. The role is kept in the session so that the demo can switch it;
 * a real application resolves the user from its security context instead.
 */
public final class DemoAccess {

    /** The roles of the demo. Contacts need {@code contacts:CREATE} and {@code contacts:UPDATE}. */
    public enum Role {
        VIEWER("Viewer: can look, cannot create or edit"),
        EDITOR("Editor: can edit, cannot create"),
        ADMIN("Admin: can create and edit");

        private final String description;

        Role(String description) {
            this.description = description;
        }

        boolean permits(String permission) {
            return switch (this) {
                case VIEWER -> false;
                case EDITOR -> permission.equals("contacts:UPDATE");
                case ADMIN -> true;
            };
        }
    }

    private static final String ROLE = DemoAccess.class.getName() + ".role";

    private DemoAccess() {
    }

    /** The CRM demo users, picked with {@code ?as=viewer|manager|admin} and kept in the session. */
    private static final java.util.Map<String, java.util.Set<String>> CRM_USERS = java.util.Map.of(
            "viewer", java.util.Set.of(),
            "manager", java.util.Set.of("crm:EXPORT", "customer:UPDATE"),
            "admin", java.util.Set.of("crm:EXPORT", "crm:UPDATE", "customer:CREATE", "customer:UPDATE"));

    private static final String CRM_USER = DemoAccess.class.getName() + ".crmUser";

    /**
     * Installs the policy for the whole application: {@code contacts:*} follows the role, {@code crm:*} follows the
     * {@code ?as=} user, {@code restricted:*} is never granted, everything else is open.
     */
    public static void install() {
        AccessPolicy.use(AccessPolicy.of(permission -> {
            if (permission.startsWith("contacts:")) {
                return role().permits(permission);
            }
            if (permission.startsWith("crm:") || permission.startsWith("customer:")) {
                return CRM_USERS.get(crmUser()).contains(permission);
            }
            return !permission.startsWith("restricted:");
        }));
    }

    private static String crmUser() {
        VaadinSession session = VaadinSession.getCurrent();
        return session != null && session.getAttribute(CRM_USER) instanceof String s ? s : session == null ? "viewer" : "admin";
    }

    /**
     * Remembers the CRM demo user for the session; an unknown or missing name leaves it as it was.
     * @param user viewer, manager or admin
     */
    static void useCrmUser(String user) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null && user != null && CRM_USERS.containsKey(user)) {
            session.setAttribute(CRM_USER, user);
        }
    }

    /** @return the role of the current session, Admin until it is switched; Viewer with no session (a background thread) */
    public static Role role() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Role.VIEWER;
        }
        Object role = session.getAttribute(ROLE);
        return role instanceof Role r ? r : Role.ADMIN;
    }

    /**
     * The block placed on the contacts page: pick a role (the page reloads so the buttons are rebuilt), or try to
     * save without the UI to see the service refuse.
     * @param bypass what saves a contact directly, as a script or another screen could
     * @return the block
     */
    public static Component roleBlock(Runnable bypass) {
        var select = com.holonplatform.vaadin.flow.components.Input.singleOptionSelect(Role.class)
                .items(Role.values())
                .label("Demo role: " + role().description)
                .build();
        select.setValue(role());
        select.addValueChangeListener(e -> {
            VaadinSession.getCurrent().setAttribute(ROLE, e.getValue());
            com.vaadin.flow.component.UI.getCurrent().getPage().reload();
        });
        var attempt = Components.button("Try to save without the UI", e -> bypass.run());
        return DivBuilder.create().fullWidth().add(select.getComponent(), attempt).build();
    }

    /**
     * Enforces the permission where the data is written, whatever the UI showed.
     * @param isNew whether the contact is new
     */
    public static void requireToSave(boolean isNew) {
        AccessPolicy.current().require(isNew ? "contacts:CREATE" : "contacts:UPDATE");
    }
}
