package com.holonplatform.workflow.spring.boot;

import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.AuthorizationPolicy;
import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.engine.DefaultAuthorizationPolicy;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowDocument;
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

/**
 * Auto-wires the engine into a Spring Boot application.
 * <p>
 * Required beans (caller-supplied or auto-detected):
 * <ul>
 *   <li>One {@link WorkflowRepository} per document type — by convention
 *       registered via
 *       {@link com.holonplatform.workflow.annotation.WorkflowAware}.</li>
 *   <li>{@link ApprovalTaskRepository}, {@link WorkflowTransitionRepository},
 *       {@link WorkflowDefinitionRepository} — Holon Datastore impls provided if absent.</li>
 *   <li>{@link ApproverDirectory} — caller-supplied; defaults to "nobody has any role".</li>
 *   <li>{@link TransactionRunner} — provided as a {@code TransactionTemplate}
 *       adapter if absent.</li>
 * </ul>
 * Optional (caller-supplied):
 * <ul>
 *   <li>{@link AuthorizationPolicy} — default is
 *       {@link DefaultAuthorizationPolicy} (safe-by-default).</li>
 *   <li>{@link WorkflowEventListener} beans — every one found is registered on
 *       every engine.</li>
 *   <li>{@link com.holonplatform.workflow.annotation.RequiresApproval}
 *       annotations on entities — picked up on context refresh and
 *       published as {@link WorkflowDefinition}s.</li>
 * </ul>
 */
@AutoConfiguration
@ConditionalOnClass(DefaultWorkflowEngine.class)
@ConditionalOnProperty(prefix = "holon.workflow", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(WorkflowProperties.class)
public class WorkflowAutoConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(WorkflowAutoConfiguration.class);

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
     * Default tenant definition publisher: publishes the
     * {@code @RequiresApproval}-derived definition for the configured
     * {@code default-tenant-id} only. Single-tenant apps are fine with
     * this. Multi-tenant apps should provide their own
     * {@link TenantDefinitionPublisher} bean returning one entry per
     * tenant.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantDefinitionPublisher tenantDefinitionPublisher(
            WorkflowProperties properties, WorkflowEngines engines) {
        String defaultTenant = properties.getDefaultTenantId();
        return () -> engines.all().stream()
                .map(e -> new TenantDefinitionPublisher.Entry(defaultTenant, e.documentType(), e))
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
        for (DefaultWorkflowEngine<? extends WorkflowDocument> engine : engines.all()) {
            Class<?> docType = engine.documentType();
            var annotation = docType.getAnnotation(
                    com.holonplatform.workflow.annotation.RequiresApproval.class);
            if (annotation == null) continue;
            String documentType = docType.getSimpleName().toLowerCase();
            List<ApprovalStage> stages = stagesFromAnnotation(annotation);
            for (TenantDefinitionPublisher.Entry entry : publisher.tenantsToPublish()) {
                if (!entry.documentType().equals(docType)) continue;
                WorkflowDefinition def = new WorkflowDefinition(
                        entry.tenantId(), documentType, true, stages);
                engine.publishWorkflowDefinition(entry.tenantId(), def);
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
