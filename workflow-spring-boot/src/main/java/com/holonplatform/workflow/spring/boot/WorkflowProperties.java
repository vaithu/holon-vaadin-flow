package com.holonplatform.workflow.spring.boot;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds to the {@code holon.workflow.*} configuration namespace:
 * <pre>{@code
 * holon:
 *   workflow:
 *     enabled: true
 *     allow-self-approval: false
 *     allow-complete-from-anyone: false
 *     default-approval-timeout-days: 2
 *     default-tenant-id: default-tenant   # for apps that don't care about multi-tenancy
 * }</pre>
 */
@ConfigurationProperties(prefix = "holon.workflow")
public class WorkflowProperties {

    private boolean enabled = true;
    private boolean allowSelfApproval = false;
    private boolean allowCompleteFromAnyone = false;
    private int defaultApprovalTimeoutDays = 2;
    /** Optional: when set, single-document-type deployments don't have to pass tenantId everywhere. */
    private String defaultTenantId = "default-tenant";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isAllowSelfApproval() { return allowSelfApproval; }
    public void setAllowSelfApproval(boolean allowSelfApproval) { this.allowSelfApproval = allowSelfApproval; }

    public boolean isAllowCompleteFromAnyone() { return allowCompleteFromAnyone; }
    public void setAllowCompleteFromAnyone(boolean allowCompleteFromAnyone) { this.allowCompleteFromAnyone = allowCompleteFromAnyone; }

    public int getDefaultApprovalTimeoutDays() { return defaultApprovalTimeoutDays; }
    public void setDefaultApprovalTimeoutDays(int defaultApprovalTimeoutDays) {
        if (defaultApprovalTimeoutDays <= 0) {
            throw new IllegalArgumentException(
                    "defaultApprovalTimeoutDays must be positive, was " + defaultApprovalTimeoutDays);
        }
        this.defaultApprovalTimeoutDays = defaultApprovalTimeoutDays;
    }

    public String getDefaultTenantId() { return defaultTenantId; }
    public void setDefaultTenantId(String defaultTenantId) { this.defaultTenantId = defaultTenantId; }
}
