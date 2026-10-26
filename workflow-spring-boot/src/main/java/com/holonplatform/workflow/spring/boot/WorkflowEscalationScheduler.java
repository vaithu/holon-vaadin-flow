package com.holonplatform.workflow.spring.boot;

import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Sweeps overdue approval tasks to their escalation role on a timer.
 *
 * <p>The engine deliberately runs no threads of its own, so without this an
 * application has to write its own scheduled job. This bean supplies the job:
 * it owns a single daemon thread, runs every engine's sweep inside the
 * application's {@link TransactionRunner}, and never lets a failed run kill the
 * timer. Switch it off with {@code holon.workflow.escalation.enabled=false} if
 * the sweep belongs in an external scheduler or a batch job instead.
 *
 * <p>It does not rely on {@code @EnableScheduling}, so it works whether or not
 * the application uses Spring's scheduling support.
 *
 * <p>Each tenant's sweep runs inside that tenant's
 * {@link WorkflowTenantBinder} scope, so applications routing data access per
 * tenant (schema-per-tenant and friends) sweep the right schema.
 */
public class WorkflowEscalationScheduler implements InitializingBean, DisposableBean, Runnable {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowEscalationScheduler.class);

    private final WorkflowAutoConfiguration.WorkflowEngines engines;
    private final TransactionRunner transactionRunner;
    private final WorkflowTenantBinder tenantBinder;
    private final List<String> tenantIds;
    private final Duration interval;

    private ScheduledExecutorService executor;

    public WorkflowEscalationScheduler(WorkflowAutoConfiguration.WorkflowEngines engines,
                                       TransactionRunner transactionRunner,
                                       WorkflowTenantBinder tenantBinder,
                                       List<String> tenantIds,
                                       Duration interval) {
        this.engines = engines;
        this.transactionRunner = transactionRunner;
        this.tenantBinder = tenantBinder;
        this.tenantIds = List.copyOf(tenantIds);
        this.interval = interval;
    }

    @Override
    public void afterPropertiesSet() {
        if (tenantIds.isEmpty() || engines.all().isEmpty()) {
            LOG.debug("Workflow escalation sweep not started: no tenants or no engines");
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "workflow-escalation");
            thread.setDaemon(true);
            return thread;
        });
        long millis = interval.toMillis();
        executor.scheduleWithFixedDelay(this, millis, millis, TimeUnit.MILLISECONDS);
        LOG.info("Workflow escalation sweep every {} for tenant(s) {}", interval, tenantIds);
    }

    @Override
    public void run() {
        for (String tenantId : tenantIds) {
            for (DefaultWorkflowEngine<?> engine : engines.all()) {
                try {
                    // The tenant is bound outside the transaction on purpose: a
                    // per-tenant DataSource or schema must be selected before
                    // the connection is acquired.
                    List<String> escalated = tenantBinder.callInTenant(tenantId,
                            () -> transactionRunner.execute(() -> engine.escalateOverdueTasks(tenantId)));
                    if (!escalated.isEmpty()) {
                        LOG.info("Escalated {} overdue {} task(s) for tenant {}",
                                escalated.size(), engine.documentType().getSimpleName(), tenantId);
                    }
                } catch (RuntimeException e) {
                    // Swallowed on purpose: a throwing task cancels the timer for good.
                    LOG.error("Escalation sweep failed for tenant {}; retrying on the next tick",
                            tenantId, e);
                }
            }
        }
    }

    @Override
    public void destroy() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
