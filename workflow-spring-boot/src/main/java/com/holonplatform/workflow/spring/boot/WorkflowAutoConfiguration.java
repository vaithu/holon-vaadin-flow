package com.holonplatform.workflow.spring.boot;

import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.AuthorizationPolicy;
import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.engine.DefaultAuthorizationPolicy;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowDocuments;
import com.holonplatform.workflow.core.persistence.ApprovalTaskRepository;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.persistence.WorkflowTransitionRepository;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreApprovalTaskRepository;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowTransitionRepository;
import com.holonplatform.workflow.core.rule.RuleFactory;
import com.holonplatform.workflow.core.timeline.TimelineService;
import com.holonplatform.workflow.event.WorkflowEventListener;
import com.holonplatform.core.datastore.Datastore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Auto-wires the engine into a Spring Boot application.
 *
 * <p>An application that adds this starter only declares its document:
 * <pre>{@code
 * @Entity(name = "order")
 * @Table(name = "orders")
 * @RequiresApproval(stages = {
 *     @Stage(amountThreshold = 10000, approverRole = "manager"),
 *     @Stage(approverRole = "director")
 * })
 * public class Order extends WorkflowDocument { ... }
 * }</pre>
 * and injects {@code DefaultWorkflowEngine<Order>} and
 * {@code WorkflowRepository<Order>} wherever it needs them. Everything in
 * between — repositories, engine, transactions, definition publishing and the
 * overdue-task sweep — is created here.
 *
 * <p>Provided automatically, each replaceable by declaring your own bean:
 * <ul>
 *   <li>one {@link WorkflowRepository} and one {@link DefaultWorkflowEngine}
 *       per {@code WorkflowDocument} entity found in the application's
 *       packages (see {@link WorkflowDocumentRegistrar});</li>
 *   <li>{@link ApprovalTaskRepository}, {@link WorkflowTransitionRepository},
 *       {@link WorkflowDefinitionRepository} — Holon Datastore implementations,
 *       with their entities registered for JPA scanning;</li>
 *   <li>{@link TransactionRunner} — a {@code TransactionTemplate} adapter;</li>
 *   <li>{@link DocumentNumberGenerator} — sequential per tenant and document
 *       type; replace it for production numbering;</li>
 *   <li>{@link AuthorizationPolicy} — {@link DefaultAuthorizationPolicy},
 *       safe-by-default and driven by {@code holon.workflow.*};</li>
 *   <li>{@link WorkflowEscalationScheduler} — sweeps overdue approvals;</li>
 *   <li>{@link ApproverDirectory} — defaults to "nobody has any role", so this
 *       is the one bean a real application always supplies.</li>
 * </ul>
 * Any {@link WorkflowEventListener} bean is registered on every engine, and any
 * {@link com.holonplatform.workflow.annotation.RequiresApproval} annotation is
 * published as a {@link WorkflowDefinition} on context refresh.
 */
@AutoConfiguration
@ConditionalOnClass(DefaultWorkflowEngine.class)
@ConditionalOnProperty(prefix = "holon.workflow", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(WorkflowProperties.class)
public class WorkflowAutoConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowAutoConfiguration.class);

    // ------------------------------------------------------------------ Document discovery

    /**
     * Registers a repository and a typed engine for every
     * {@code WorkflowDocument} entity, and makes the engine's own entities
     * visible to JPA. Static, because a {@code BeanFactoryPostProcessor} has to
     * be instantiated before the rest of the configuration.
     */
    @Bean
    static WorkflowDocumentRegistrar workflowDocumentRegistrar() {
        return new WorkflowDocumentRegistrar();
    }

    // ------------------------------------------------------------------ Datastore repository defaults

    @Bean
    @ConditionalOnMissingBean
    public DatastoreApprovalTaskRepository approvalTaskRepository(Datastore datastore) {
        return new DatastoreApprovalTaskRepository(datastore);
    }

    @Bean
    @ConditionalOnMissingBean
    public DatastoreWorkflowDefinitionRepository workflowDefinitionRepository(Datastore datastore) {
        return new DatastoreWorkflowDefinitionRepository(datastore);
    }

    @Bean
    @ConditionalOnMissingBean
    public DatastoreWorkflowTransitionRepository workflowTransitionRepository(Datastore datastore) {
        return new DatastoreWorkflowTransitionRepository(datastore);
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

    @Bean
    @ConditionalOnMissingBean
    public ApproverDirectory approverDirectory() {
        return ApproverDirectory.none();
    }

    /**
     * Sequential numbers per tenant and document type, so documents are
     * readable out of the box without any configuration. The counter lives in
     * the JVM: it restarts from one after a restart and two nodes will hand out
     * the same number, so production deployments should declare their own bean
     * backed by a database sequence.
     */
    @Bean
    @ConditionalOnMissingBean
    public DocumentNumberGenerator documentNumberGenerator() {
        Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
        return (tenantId, documentType) -> {
            long next = counters.computeIfAbsent(tenantId + '/' + documentType, k -> new AtomicLong())
                    .incrementAndGet();
            return "%s-%06d".formatted(documentType.toUpperCase(Locale.ROOT), next);
        };
    }

    /**
     * No tenant binding by default. Applications whose data access is routed
     * per tenant declare their own — see {@link WorkflowTenantBinder}.
     *
     * @return the pass-through binder
     */
    @Bean
    @ConditionalOnMissingBean
    public WorkflowTenantBinder workflowTenantBinder() {
        return WorkflowTenantBinder.passthrough();
    }

    /**
     * Runs the overdue-approval sweep the engine itself cannot run, because it
     * owns no threads. Disable with
     * {@code holon.workflow.escalation.enabled=false} when an external
     * scheduler owns the job.
     */
    @Bean(initMethod = "afterPropertiesSet", destroyMethod = "destroy")
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "holon.workflow.escalation", name = "enabled", matchIfMissing = true)
    public WorkflowEscalationScheduler workflowEscalationScheduler(
            WorkflowEngines engines, TransactionRunner transactionRunner,
            WorkflowTenantBinder tenantBinder, WorkflowProperties props) {
        return new WorkflowEscalationScheduler(engines, transactionRunner, tenantBinder,
                props.resolveTenantIds(), props.getEscalation().getInterval());
    }

    @Bean
    @ConditionalOnMissingBean
    public RuleFactory ruleFactory() {
        return new RuleFactory();
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthorizationPolicy authorizationPolicy(WorkflowProperties props) {
        return DefaultAuthorizationPolicy.fromEngineConfig(
                props.isAllowSelfApproval(), props.isAllowCompleteFromAnyone());
    }

    @Bean
    @ConditionalOnMissingBean
    public TimelineService timelineService() {
        return new TimelineService();
    }

    /**
     * Default tenant definition publisher: publishes each
     * {@code @RequiresApproval}-derived definition for every tenant in
     * {@code holon.workflow.tenant-ids}, or for {@code default-tenant-id} when
     * that list is empty. Applications whose tenants are only known at runtime,
     * or that need per-tenant thresholds, declare their own
     * {@link TenantDefinitionPublisher} bean.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantDefinitionPublisher tenantDefinitionPublisher(
            WorkflowProperties properties, WorkflowEngines engines) {
        List<String> tenants = properties.resolveTenantIds();
        return () -> tenants.stream()
                .flatMap(tenant -> engines.all().stream()
                        .map(e -> new TenantDefinitionPublisher.Entry(tenant, e.documentType(), e)))
                .toList();
    }

    // ------------------------------------------------------------------ Engine factory

    /**
     * One engine per {@link WorkflowRepository} bean in the context. The
     * caller decides how many repos to expose; usually one per document
     * type.
     */
    @Bean
    @ConditionalOnMissingBean
    public WorkflowEngines workflowEngines(
            ObjectProvider<WorkflowRepository<?>> documentRepositoryProvider,
            WorkflowTransitionRepository transitions,
            ApprovalTaskRepository tasks,
            WorkflowDefinitionRepository definitions,
            TransactionRunner tx,
            ApproverDirectory directory,
            RuleFactory ruleFactory,
            AuthorizationPolicy policy,
            ObjectProvider<WorkflowEventListener> listenerProvider,
            WorkflowProperties props) {

        List<WorkflowRepository<?>> repos = new ArrayList<>();
        documentRepositoryProvider.forEach(repos::add);

        List<WorkflowEventListener> listeners = new ArrayList<>();
        listenerProvider.forEach(listeners::add);

        List<DefaultWorkflowEngine<? extends WorkflowDocument>> engines = new ArrayList<>();
        for (WorkflowRepository<?> repo : repos) {
            DefaultWorkflowEngine<? extends WorkflowDocument> engine = DefaultWorkflowEngine.builder(
                            uncheckedRepo(repo), transitions, tasks, definitions)
                    .approverDirectory(directory)
                    .ruleFactory(ruleFactory)
                    .transactionRunner(tx)
                    .authorizationPolicy(policy)
                    .defaultApprovalTimeoutDays(props.getDefaultApprovalTimeoutDays())
                    .build();
            // Every WorkflowEventListener bean is attached to every engine; listeners
            // filter on the event type (and document id) themselves.
            listeners.forEach(engine::registerListener);
            engines.add(engine);
        }
        LOG.info("Built {} workflow engine(s) for {} document repository/ies, {} event listener(s)",
                engines.size(), repos.size(), listeners.size());
        return new WorkflowEngines(engines);
    }

    @SuppressWarnings("unchecked")
    private static <T extends WorkflowDocument> WorkflowRepository<T> uncheckedRepo(WorkflowRepository<?> repo) {
        return (WorkflowRepository<T>) repo;
    }

    /**
     * Holds the list of built engines. The {@code @RequiresApproval}
     * processor and any caller code that wants to drive a specific engine
     * can get to them via {@link #forDocumentClass}.
     */
    public static final class WorkflowEngines {
        private final List<DefaultWorkflowEngine<? extends WorkflowDocument>> engines;

        public WorkflowEngines(List<DefaultWorkflowEngine<? extends WorkflowDocument>> engines) {
            this.engines = List.copyOf(engines);
        }

        public List<DefaultWorkflowEngine<? extends WorkflowDocument>> all() {
            return engines;
        }

        @SuppressWarnings("unchecked")
        public <T extends WorkflowDocument> DefaultWorkflowEngine<T> forDocumentClass(Class<T> documentClass) {
            for (DefaultWorkflowEngine<? extends WorkflowDocument> e : engines) {
                if (documentClass.equals(e.documentType())) {
                    return (DefaultWorkflowEngine<T>) e;
                }
            }
            return null;
        }
    }

    // ------------------------------------------------------------------ @RequiresApproval processor

    /**
     * After the context is fully refreshed, look at every
     * {@link WorkflowRepository} bean: each repo's {@code entityType()} is a
     * document class that may carry a
     * {@link com.holonplatform.workflow.annotation.RequiresApproval} annotation.
     * If so, publish the corresponding {@link WorkflowDefinition} for each
     * tenant the app's {@link TenantDefinitionPublisher} returns.
     * <p>
     * Looking through repos (rather than every bean) avoids classpath
     * scanning and only touches document types the engine already knows
     * about.
     * <p>
     * Single-tenant apps can leave the default publisher alone — it
     * publishes the {@code @RequiresApproval} definition for the
     * configured {@code holon.workflow.default-tenant-id}. Multi-tenant
     * apps should provide their own {@link TenantDefinitionPublisher} bean
     * returning one entry per tenant.
     */
    @EventListener
    public void publishFromAnnotations(ContextRefreshedEvent ev) {
        ApplicationContext c = ev.getApplicationContext();
        WorkflowEngines engines = c.getBean(WorkflowEngines.class);
        TenantDefinitionPublisher publisher = c.getBean(TenantDefinitionPublisher.class);
        WorkflowTenantBinder tenantBinder = c.getBean(WorkflowTenantBinder.class);
        for (DefaultWorkflowEngine<? extends WorkflowDocument> engine : engines.all()) {
            Class<?> docType = engine.documentType();
            var annotation = docType.getAnnotation(
                    com.holonplatform.workflow.annotation.RequiresApproval.class);
            if (annotation == null) continue;
            String documentType = WorkflowDocuments.documentTypeOf(docType);
            List<ApprovalStage> stages = stagesFromAnnotation(annotation);
            for (TenantDefinitionPublisher.Entry entry : publisher.tenantsToPublish()) {
                if (!entry.documentType().equals(docType)) continue;
                WorkflowDefinition def = new WorkflowDefinition(
                        entry.tenantId(), documentType, true, stages);
                tenantBinder.runInTenant(entry.tenantId(),
                        () -> engine.publishWorkflowDefinition(entry.tenantId(), def));
                LOG.info("Published workflow definition for {} (tenant {})", documentType, entry.tenantId());
            }
        }
    }

    private static List<ApprovalStage> stagesFromAnnotation(
            com.holonplatform.workflow.annotation.RequiresApproval a) {
        var stages = a.stages();
        if (stages.length > 0) {
            List<ApprovalStage> built = new ArrayList<>();
            for (int i = 0; i < stages.length; i++) {
                var s = stages[i];
                Integer timeoutDays = s.timeoutDays() > 0 ? s.timeoutDays() : null;
                String escalationRole = s.escalationRole().isBlank() ? null : s.escalationRole();
                RuleDefinition rd = s.amountThreshold() > 0
                        ? RuleDefinition.amount(Double.toString(s.amountThreshold()), s.approverRole())
                        : RuleDefinition.any(s.approverRole());
                built.add(new ApprovalStage("stage-" + (i + 1), List.of(rd), timeoutDays, escalationRole));
            }
            return built;
        }
        // Single-stage back-compat: a flat amount+role.
        RuleDefinition rd = a.amountThreshold() > 0
                ? RuleDefinition.amount(Double.toString(a.amountThreshold()), a.approverRole())
                : RuleDefinition.any(a.approverRole());
        return List.of(new ApprovalStage("default", List.of(rd)));
    }
}
