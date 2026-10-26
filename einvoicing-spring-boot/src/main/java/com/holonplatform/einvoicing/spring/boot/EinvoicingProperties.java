package com.holonplatform.einvoicing.spring.boot;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Binds to the {@code holon.einvoicing.*} configuration namespace:
 * <pre>{@code
 * holon:
 *   einvoicing:
 *     enabled: true
 *     default-tenant-id: default-tenant   # for apps that don't care about multi-tenancy
 *     tenant-ids: []                      # multi-tenant apps list their tenants here
 *     refresh:
 *       enabled: true
 *       interval: 5m
 * }</pre>
 * Every value has a working default, so the starter needs no configuration at all.
 */
@ConfigurationProperties(prefix = "holon.einvoicing")
public class EinvoicingProperties {

    private boolean enabled = true;
    /** Optional: when set, single-tenant deployments don't have to pass tenantId everywhere. */
    private String defaultTenantId = "default-tenant";
    /**
     * The tenants the starter sweeps for a status refresh. Empty (the default)
     * means "just {@link #getDefaultTenantId()}".
     */
    private List<String> tenantIds = new ArrayList<>();

    @NestedConfigurationProperty
    private Refresh refresh = new Refresh();

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getDefaultTenantId() { return defaultTenantId; }
    public void setDefaultTenantId(String defaultTenantId) { this.defaultTenantId = defaultTenantId; }

    public List<String> getTenantIds() { return tenantIds; }
    public void setTenantIds(List<String> tenantIds) { this.tenantIds = tenantIds; }

    public Refresh getRefresh() { return refresh; }
    public void setRefresh(Refresh refresh) { this.refresh = refresh; }

    /** The configured tenants, falling back to the single default tenant. */
    public List<String> resolveTenantIds() {
        return tenantIds.isEmpty() ? List.of(defaultTenantId) : List.copyOf(tenantIds);
    }

    /** Settings for the built-in {@code SUBMITTED}-status refresh sweep. */
    public static class Refresh {

        private boolean enabled = true;
        private Duration interval = Duration.ofMinutes(5);

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }

        public Duration getInterval() { return interval; }
        public void setInterval(Duration interval) {
            if (interval == null || interval.isZero() || interval.isNegative()) {
                throw new IllegalArgumentException("refresh.interval must be positive, was " + interval);
            }
            this.interval = interval;
        }
    }
}
