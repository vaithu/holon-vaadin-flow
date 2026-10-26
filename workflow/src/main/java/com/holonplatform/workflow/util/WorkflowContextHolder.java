package com.holonplatform.workflow.util;

import com.holonplatform.workflow.core.model.WorkflowContext;

/**
 * ThreadLocal holder for the current {@link WorkflowContext}, so deeply
 * nested collaborators (custom rules, callbacks) can access tenant/user
 * without it being threaded through every method signature. The engine
 * itself always receives context explicitly; this is a convenience for
 * app code invoked indirectly by the engine.
 */
public final class WorkflowContextHolder {

    private static final ThreadLocal<WorkflowContext> CURRENT = new ThreadLocal<>();

    private WorkflowContextHolder() {
    }

    public static void set(WorkflowContext context) {
        CURRENT.set(context);
    }

    public static WorkflowContext get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
