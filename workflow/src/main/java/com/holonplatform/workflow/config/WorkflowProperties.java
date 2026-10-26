package com.holonplatform.workflow.config;

/**
 * Binds to the {@code holon.workflow.*} configuration namespace, e.g.:
 * <pre>{@code
 * holon:
 *   workflow:
 *     enabled: true
 *     default-approval-timeout-days: 2
 * }</pre>
 * Framework-neutral on its own (plain getters/setters); the
 * {@code @ConfigurationProperties} annotation binding this class to Spring
 * Boot's environment lives in the spring-boot-starter module so the core
 * engine has no Spring dependency.
 * <p>
 * Only the fields the engine actually reads are kept. Notification-channel
 * and audit-enable flags were removed because the engine doesn't act on
 * them — apps wire notification and audit themselves via
 * {@code WorkflowEventListener} / {@code WorkflowCallback}.
 */
public class WorkflowProperties {

    private boolean enabled = true;
    private int defaultApprovalTimeoutDays = 2;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getDefaultApprovalTimeoutDays() {
        return defaultApprovalTimeoutDays;
    }

    public void setDefaultApprovalTimeoutDays(int defaultApprovalTimeoutDays) {
        if (defaultApprovalTimeoutDays <= 0) {
            throw new IllegalArgumentException(
                    "defaultApprovalTimeoutDays must be positive, was " + defaultApprovalTimeoutDays);
        }
        this.defaultApprovalTimeoutDays = defaultApprovalTimeoutDays;
    }
}
