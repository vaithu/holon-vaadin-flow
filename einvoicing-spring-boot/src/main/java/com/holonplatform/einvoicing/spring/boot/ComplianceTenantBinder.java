package com.holonplatform.einvoicing.spring.boot;

import java.util.function.Supplier;

/**
 * Binds a tenant for work the starter performs on its own threads.
 *
 * <p>The engine takes {@code tenantId} as an explicit parameter, so request
 * threads need nothing from this SPI: the caller already knows the tenant.
 * The starter, however, runs the status-refresh sweep with no inbound request
 * behind it (a daemon thread). In a multi-tenant application whose data
 * access is routed per tenant — a schema-per-tenant {@code DataSource}, a
 * tenant-scoped {@code Datastore}, a row-level-security session variable —
 * that sweep would otherwise run against whatever the "no tenant bound"
 * fallback is, which is the wrong schema.
 *
 * <p>Supplying this bean makes the starter establish the tenant's ambient
 * context around each sweep iteration, outside the transaction, so the
 * connection is acquired with the tenant already bound.
 *
 * <p>With {@code holon-saas}:
 *
 * <pre>{@code
 * @Bean
 * ComplianceTenantBinder complianceTenantBinder(TenantDetailsLoader loader) {
 *     return new ComplianceTenantBinder() {
 *         @Override
 *         public <T> T callInTenant(String tenantId, Supplier<T> action) {
 *             return TenantContextTemplate.call(loader.load(tenantId), action);
 *         }
 *     };
 * }
 * }</pre>
 *
 * <p>An anonymous class rather than a lambda, because the method is generic.
 *
 * <p>When no bean is declared the starter uses {@link #passthrough()}, which
 * runs the action as-is — correct for single-tenant applications and for
 * discriminator-column multi-tenancy, where the {@code tenantId} the engine
 * already filters on is the whole story.
 */
public interface ComplianceTenantBinder {

    /**
     * Runs {@code action} with {@code tenantId} bound as the ambient tenant,
     * restoring whatever was bound before on the way out.
     *
     * @param <T>      the action's result type
     * @param tenantId the tenant to bind, never {@code null}
     * @param action   the work to run, never {@code null}
     * @return the action's result
     */
    <T> T callInTenant(String tenantId, Supplier<T> action);

    /**
     * Runs {@code action} with {@code tenantId} bound as the ambient tenant.
     *
     * @param tenantId the tenant to bind, never {@code null}
     * @param action   the work to run, never {@code null}
     */
    default void runInTenant(String tenantId, Runnable action) {
        callInTenant(tenantId, () -> {
            action.run();
            return null;
        });
    }

    /**
     * A binder that binds nothing and simply runs the action.
     *
     * @return the no-op binder used when the application declares none
     */
    static ComplianceTenantBinder passthrough() {
        return new ComplianceTenantBinder() {
            @Override
            public <T> T callInTenant(String tenantId, Supplier<T> action) {
                return action.get();
            }

            @Override
            public String toString() {
                return "ComplianceTenantBinder.passthrough";
            }
        };
    }
}
