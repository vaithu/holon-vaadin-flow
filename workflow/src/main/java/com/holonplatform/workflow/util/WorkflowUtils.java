package com.holonplatform.workflow.util;

/** Small shared helpers used across the engine implementation. */
public final class WorkflowUtils {

    private WorkflowUtils() {
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value;
    }

    public static boolean isRoleToken(String approverToken) {
        return approverToken != null && approverToken.startsWith("role:");
    }

    public static boolean isDepartmentToken(String approverToken) {
        return approverToken != null && approverToken.startsWith("department:");
    }

    public static boolean isHierarchyToken(String approverToken) {
        return approverToken != null && approverToken.startsWith("hierarchy:");
    }
}
