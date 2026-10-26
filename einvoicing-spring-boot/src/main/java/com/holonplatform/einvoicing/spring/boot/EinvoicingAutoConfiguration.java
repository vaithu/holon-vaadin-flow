package com.holonplatform.einvoicing.spring.boot;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.IdempotencyStore;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.JurisdictionProfileRegistry;
import com.holonplatform.einvoicing.api.TransactionRunner;
import com.holonplatform.einvoicing.core.engine.DefaultComplianceEngine;
import com.holonplatform.einvoicing.core.engine.DefaultJurisdictionProfileRegistry;
import com.holonplatform.einvoicing.core.persistence.CompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.SubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;
import com.holonplatform.einvoicing.core.persistence.datastore.DatastoreCompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.datastore.DatastoreIdempotencyStore;
import com.holonplatform.einvoicing.core.persistence.datastore.DatastoreInvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.datastore.DatastoreSubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.datastore.DatastoreTransportDocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;

/**
 * Auto-wires the compliance engine into a Spring Boot application.
 *
 * <p>An application that adds this starter gets a ready-to-use
 * {@link ComplianceEngine} bean, backed by the Holon {@link Datastore}, with
 * no configuration required. It only has to:
 * <ul>
 *   <li>declare a {@link JurisdictionProfile} bean per jurisdiction it
 *       operates in — the engine ships none, since no jurisdiction's rules
 *       are assumed;</li>
 *   <li>publish a {@code CompliancePolicy} per tenant/jurisdiction/document
 *       kind it requires (e.g. from a startup
 *       {@code ApplicationRunner} calling {@code policies.publish(...)}) —
 *       absence of a policy means "not required", never "assume a mandate
 *       exists".</li>
 * </ul>
 *
 * <p>Provided automatically, each replaceable by declaring your own bean:
 * <ul>
 *   <li>the five {@code Datastore*Repository} implementations, with their
 *       entities registered for JPA scanning (see
 *       {@link EinvoicingEntityRegistrar});</li>
 *   <li>{@link TransactionRunner} — a {@code TransactionTemplate} adapter;</li>
 *   <li>{@link JurisdictionProfileRegistry} — collects every
 *       {@link JurisdictionProfile} bean in the context;</li>
 *   <li>{@link ComplianceTenantBinder} — a no-op pass-through;</li>
 *   <li>{@link ComplianceRefreshScheduler} — polls {@code SUBMITTED} documents
 *       for a status update.</li>
 * </ul>
 */
@AutoConfiguration
@ConditionalOnClass(DefaultComplianceEngine.class)
@ConditionalOnProperty(prefix = "holon.einvoicing", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(EinvoicingProperties.class)
public class EinvoicingAutoConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(EinvoicingAutoConfiguration.class);

    // ------------------------------------------------------------------ Entity scanning

    /**
     * Makes the engine's own entities visible to JPA. Static, because a
     * {@code BeanFactoryPostProcessor} has to be instantiated before the rest
     * of the configuration.
     */
    @Bean
    static EinvoicingEntityRegistrar einvoicingEntityRegistrar() {
        return new EinvoicingEntityRegistrar();
    }

    // ------------------------------------------------------------------ Datastore repository defaults

    @Bean
    @ConditionalOnMissingBean
    public InvoiceComplianceRepository invoiceComplianceRepository(Datastore datastore) {
        return new DatastoreInvoiceComplianceRepository(datastore);
    }

    @Bean
    @ConditionalOnMissingBean
    public TransportDocumentRepository transportDocumentRepository(Datastore datastore) {
        return new DatastoreTransportDocumentRepository(datastore);
    }

    @Bean
    @ConditionalOnMissingBean
    public SubmissionRecordRepository submissionRecordRepository(Datastore datastore) {
        return new DatastoreSubmissionRecordRepository(datastore);
    }

    @Bean
    @ConditionalOnMissingBean
    public CompliancePolicyRepository compliancePolicyRepository(Datastore datastore) {
        return new DatastoreCompliancePolicyRepository(datastore);
    }

    @Bean
    @ConditionalOnMissingBean
    public IdempotencyStore idempotencyStore(Datastore datastore) {
        return new DatastoreIdempotencyStore(datastore);
    }

    // ------------------------------------------------------------------ Transaction adapter

    @Bean
    @ConditionalOnMissingBean
    public TransactionRunner transactionRunner(PlatformTransactionManager txm) {
        TransactionTemplate template = new TransactionTemplate(txm);
        return new TransactionRunner() {
            @Override
            public <T> T execute(java.util.function.Supplier<T> work) {
                return template.execute(status -> work.get());
            }
        };
    }

    // ------------------------------------------------------------------ Other defaults

    /**
     * Collects every {@link JurisdictionProfile} bean in the context, so
     * applications only have to declare the profile itself.
     */
    @Bean
    @ConditionalOnMissingBean
    public JurisdictionProfileRegistry jurisdictionProfileRegistry(ObjectProvider<JurisdictionProfile> profiles) {
        DefaultJurisdictionProfileRegistry registry = new DefaultJurisdictionProfileRegistry();
        profiles.forEach(registry::register);
        return registry;
    }

    /**
     * No tenant binding by default. Applications whose data access is routed
     * per tenant declare their own — see {@link ComplianceTenantBinder}.
     *
     * @return the pass-through binder
     */
    @Bean
    @ConditionalOnMissingBean
    public ComplianceTenantBinder complianceTenantBinder() {
        return ComplianceTenantBinder.passthrough();
    }

    /**
     * Polls jurisdictions for the current status of every {@code SUBMITTED}
     * document the engine itself cannot poll, because it owns no threads.
     * Disable with {@code holon.einvoicing.refresh.enabled=false} when an
     * external scheduler owns the job.
     */
    @Bean(initMethod = "afterPropertiesSet", destroyMethod = "destroy")
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "holon.einvoicing.refresh", name = "enabled", matchIfMissing = true)
    public ComplianceRefreshScheduler complianceRefreshScheduler(ComplianceEngine engine,
            InvoiceComplianceRepository complianceRecords, TransportDocumentRepository transportDocuments,
            TransactionRunner transactionRunner, ComplianceTenantBinder tenantBinder, EinvoicingProperties props) {
        return new ComplianceRefreshScheduler(engine, complianceRecords, transportDocuments, transactionRunner,
                tenantBinder, props.resolveTenantIds(), props.getRefresh().getInterval());
    }

    // ------------------------------------------------------------------ Engine factory

    @Bean
    @ConditionalOnMissingBean
    public ComplianceEngine complianceEngine(InvoiceComplianceRepository complianceRecords,
            TransportDocumentRepository transportDocuments, SubmissionRecordRepository submissions,
            CompliancePolicyRepository policies, JurisdictionProfileRegistry profiles, IdempotencyStore idempotency,
            TransactionRunner transactionRunner) {
        LOG.info("Built compliance engine backed by the Holon Datastore");
        return new DefaultComplianceEngine(complianceRecords, transportDocuments, submissions, policies, profiles,
                idempotency, Clock.systemUTC(), transactionRunner);
    }
}
