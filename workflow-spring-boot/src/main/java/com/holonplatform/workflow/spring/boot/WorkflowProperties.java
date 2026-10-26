package com.holonplatform.workflow.spring.boot;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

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
 *     tenant-ids: []                      # multi-tenant apps list their tenants here
 *     escalation:
 *       enabled: true
 *       interval: 5m
 * }</pre>
 * Every value has a working default, so the starter needs no configuration at all.
 */
@ConfigurationProperties(prefix = "holon.workflow")
public class WorkflowProperties {

    private boolean enabled = true;
    private boolean allowSelfApproval = false;
    private boolean allowCompleteFromAnyone = false;
    private int defaultApprovalTimeoutDays = 2;
    /** Optional: when set, single-document-type deployments don't have to pass tenantId everywhere. */
    private String defaultTenantId = "default-tenant";
    /**
     * The tenants the starter publishes definitions for and sweeps for overdue
     * tasks. Empty (the default) means "just {@link #getDefaultTenantId()}".
     */
    private List<String> tenantIds = new ArrayList<>();

    @NestedConfigurationProperty
    private Escalation escalation = new Escalation();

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

    public List<String> getTenantIds() { return tenantIds; }
    public void setTenantIds(List<String> tenantIds) { this.tenantIds = tenantIds; }

    public Escalation getEscalation() { return escalation; }
    public void setEscalation(Escalation escalation) { this.escalation = escalation; }

    /** The configured tenants, falling back to the single default tenant. */
    public List<String> resolveTenantIds() {
        return tenantIds.isEmpty() ? List.of(defaultTenantId) : List.copyOf(tenantIds);
    }

    /** Settings for the built-in overdue-approval sweep. */
    public static class Escalation {

        private boolean enabled = true;
        private Duration interval = Duration.ofMinutes(5);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }

        public Duration getInterval() { return interval; }
        public void setInterval(Duration interval) {
            if (interval == null || interval.isZero() || interval.isNegative()) {
                throw new IllegalArgumentException("escalation.interval must be positive, was " + interval);
            }
            this.interval = interval;
        }
    }
}
