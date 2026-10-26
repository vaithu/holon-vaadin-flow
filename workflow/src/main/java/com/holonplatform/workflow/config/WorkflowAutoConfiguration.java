package com.holonplatform.workflow.config;

import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.rule.RuleFactory;

/**
 * Assembles a {@link DefaultWorkflowEngine} from a
 * {@link PersistenceConfiguration}, an {@link ApproverDirectory}, a
 * {@link TransactionRunner} and {@link WorkflowProperties}. Contains no
 * Spring annotations, so the core module stays dependency-free; a Spring Boot
 * starter would call this from a {@code @Bean} method.
 */
public final class WorkflowAutoConfiguration {

    private WorkflowAutoConfiguration() {
    }

    public static <T extends WorkflowDocument> DefaultWorkflowEngine<T> buildDefaultEngine(
            PersistenceConfiguration<T> persistence, ApproverDirectory directory, TransactionRunner tx,
            RuleFactory ruleFactory, WorkflowProperties properties) {
        return DefaultWorkflowEngine.builder(
                        persistence.documentRepository(),
                        persistence.transitionRepository(),
                        persistence.approvalTaskRepository(),
                        persistence.definitionRepository())
                .approverDirectory(directory)
                .transactionRunner(tx)
                .ruleFactory(ruleFactory)
                .defaultApprovalTimeoutDays(properties.getDefaultApprovalTimeoutDays())
                .build();
    }
}
