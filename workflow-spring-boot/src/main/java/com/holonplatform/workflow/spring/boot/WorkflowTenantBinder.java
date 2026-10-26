package com.holonplatform.workflow.spring.boot;

import java.util.function.Supplier;

/**
 * Binds a tenant for work the starter performs on its own threads.
 *
 * <p>The engine takes {@code tenantId} as an explicit parameter, so request
 * threads need nothing from this SPI: the caller already knows the tenant. The
 * starter, however, runs two things with no inbound request behind them — the
 * escalation sweep (a daemon thread) and the {@code @RequiresApproval} publish
 * step (context refresh). In a multi-tenant application whose data access is
 * routed per tenant — a schema-per-tenant {@code DataSource}, a tenant-scoped
 * {@code Datastore}, a row-level-security session variable — those two would
 * otherwise run against whatever the "no tenant bound" fallback is, which is
 * the wrong schema.
 *
 * <p>Supplying this bean makes the starter establish the tenant's ambient
 * context around each unit of work, outside the transaction, so the connection
 * is acquired with the tenant already bound.
 *
 * <p>With {@code holon-saas}:
 *
 * <pre>{@code
 * @Bean
 * WorkflowTenantBinder workflowTenantBinder(TenantDetailsLoader loader) {
 *     return new WorkflowTenantBinder() {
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
public interface WorkflowTenantBinder {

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
    static WorkflowTenantBinder passthrough() {
        return new WorkflowTenantBinder() {
            @Override
            public <T> T callInTenant(String tenantId, Supplier<T> action) {
                return action.get();
            }

            @Override
            public String toString() {
                return "WorkflowTenantBinder.passthrough";
            }
        };
    }
}
