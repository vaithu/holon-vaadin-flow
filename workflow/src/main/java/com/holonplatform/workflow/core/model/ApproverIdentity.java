package com.holonplatform.workflow.core.model;

import java.util.Set;

/** Who is asking for tasks: their id plus the roles and department that can make tasks eligible for them. */
public record ApproverIdentity(String userId, Set<String> roles, String department) {

    public ApproverIdentity {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    /** True if {@code task} may be actioned by this identity. */
    public boolean isEligibleFor(ApprovalTask task) {
        return (task.getAssignedTo() != null && task.getAssignedTo().equals(userId))
                || (task.getAssignedRole() != null && roles.contains(task.getAssignedRole()))
                || (task.getAssignedDepartment() != null && task.getAssignedDepartment().equals(department));
    }
}
