package com.holonplatform.workflow.api;

import java.util.Optional;
import java.util.Set;

/**
 * The engine's view of "who is this user": roles, department and manager.
 * Apps implement it on top of their own user management (Spring Security,
 * an HR table, ...). Only {@link #rolesOf} is mandatory; department and
 * hierarchy rules need the other two.
 */
public interface ApproverDirectory {

    Set<String> rolesOf(String tenantId, String userId);

    default Optional<String> departmentOf(String tenantId, String userId) {
        return Optional.empty();
    }

    default Optional<String> managerOf(String tenantId, String userId) {
        return Optional.empty();
    }

    /** A directory that knows nobody: only tasks assigned to an explicit user id can be actioned. */
    static ApproverDirectory none() {
        return (tenantId, userId) -> Set.of();
    }
}
