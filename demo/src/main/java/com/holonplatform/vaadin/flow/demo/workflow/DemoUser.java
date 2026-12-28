package com.holonplatform.vaadin.flow.demo.workflow;

import java.util.List;

/**
 * A pretend signed-in user. The engine only ever sees the id and the group names, as plain
 * strings. In a real application both come from your security context (Spring Security
 * authorities, a Holon realm, ...), and group names must match {@code flowable:candidateGroups}
 * in the diagram.
 */
public record DemoUser(String id, String displayName, List<String> groups) {

    public static final List<DemoUser> ALL = List.of(
            new DemoUser("alice", "Alice (sales)", List.of("SALES")),
            new DemoUser("bob", "Bob (manager)", List.of("MANAGER")),
            new DemoUser("carol", "Carol (finance director)", List.of("FINANCE_DIRECTOR")),
            new DemoUser("dave", "Dave (IT)", List.of("IT")),
            new DemoUser("erin", "Erin (HR)", List.of("HR")),
            new DemoUser("frank", "Frank (facilities)", List.of("FACILITIES")));

    @Override
    public String toString() {
        return displayName;
    }
}
