package com.holonplatform.einvoicing.spring.boot;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.TransactionRunner;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;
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
 * Polls jurisdictions for the current status of every {@code SUBMITTED}
 * compliance record and transport document, on a timer.
 *
 * <p>The engine deliberately runs no threads of its own — {@link ComplianceEngine#refreshInvoiceComplianceStatus}
 * and {@link ComplianceEngine#refreshTransportDocumentStatus} only run when called. This bean supplies the
 * calling: it owns a single daemon thread, binds each tenant via {@link ComplianceTenantBinder}, wraps each
 * refresh in the application's {@link TransactionRunner}, and never lets a failed tenant or document stop the
 * rest of the sweep. Switch it off with {@code holon.einvoicing.refresh.enabled=false} when an external
 * scheduler owns the job, or when the application only ever refreshes status synchronously (e.g. from a
 * webhook).
 *
 * <p>It does not rely on {@code @EnableScheduling}, so it works whether or not the application uses Spring's
 * scheduling support.
 */
public class ComplianceRefreshScheduler implements InitializingBean, DisposableBean, Runnable {

    private static final Logger LOG = LoggerFactory.getLogger(ComplianceRefreshScheduler.class);

    private final ComplianceEngine engine;
    private final InvoiceComplianceRepository complianceRecords;
    private final TransportDocumentRepository transportDocuments;
    private final TransactionRunner transactionRunner;
    private final ComplianceTenantBinder tenantBinder;
    private final List<String> tenantIds;
    private final Duration interval;

    private ScheduledExecutorService executor;

    public ComplianceRefreshScheduler(ComplianceEngine engine, InvoiceComplianceRepository complianceRecords,
            TransportDocumentRepository transportDocuments, TransactionRunner transactionRunner,
            ComplianceTenantBinder tenantBinder, List<String> tenantIds, Duration interval) {
        this.engine = engine;
        this.complianceRecords = complianceRecords;
        this.transportDocuments = transportDocuments;
        this.transactionRunner = transactionRunner;
        this.tenantBinder = tenantBinder;
        this.tenantIds = List.copyOf(tenantIds);
        this.interval = interval;
    }

    @Override
    public void afterPropertiesSet() {
        if (tenantIds.isEmpty()) {
            LOG.debug("Compliance refresh sweep not started: no tenants configured");
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "einvoicing-refresh");
            thread.setDaemon(true);
            return thread;
        });
        long millis = interval.toMillis();
        executor.scheduleWithFixedDelay(this, millis, millis, TimeUnit.MILLISECONDS);
        LOG.info("Compliance status refresh sweep every {} for tenant(s) {}", interval, tenantIds);
    }

    @Override
    public void run() {
        for (String tenantId : tenantIds) {
            try {
                // The tenant is bound outside the transaction on purpose: a
                // per-tenant DataSource or schema must be selected before
                // the connection is acquired.
                tenantBinder.runInTenant(tenantId, () -> {
                    refreshInvoiceCompliance(tenantId);
                    refreshTransportDocuments(tenantId);
                });
            } catch (RuntimeException e) {
                // Swallowed on purpose: a throwing tenant cancels the timer for good.
                LOG.error("Compliance refresh sweep failed for tenant {}; retrying on the next tick", tenantId, e);
            }
        }
    }

    private void refreshInvoiceCompliance(String tenantId) {
        List<InvoiceComplianceRecord> submitted =
                transactionRunner.execute(() -> complianceRecords.findByStatus(tenantId, ComplianceStatus.SUBMITTED));
        for (InvoiceComplianceRecord record : submitted) {
            transactionRunner.execute(() -> engine.refreshInvoiceComplianceStatus(tenantId, record.getId()));
        }
        if (!submitted.isEmpty()) {
            LOG.info("Refreshed {} invoice compliance record(s) for tenant {}", submitted.size(), tenantId);
        }
    }

    private void refreshTransportDocuments(String tenantId) {
        List<TransportDocument> submitted =
                transactionRunner.execute(() -> transportDocuments.findByStatus(tenantId, ComplianceStatus.SUBMITTED));
        for (TransportDocument document : submitted) {
            transactionRunner.execute(() -> engine.refreshTransportDocumentStatus(tenantId, document.getId()));
        }
        if (!submitted.isEmpty()) {
            LOG.info("Refreshed {} transport document(s) for tenant {}", submitted.size(), tenantId);
        }
    }

    @Override
    public void destroy() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
