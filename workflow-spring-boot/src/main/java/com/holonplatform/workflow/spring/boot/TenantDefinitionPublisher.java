package com.holonplatform.workflow.spring.boot;

import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowDocument;

import java.util.List;

/**
 * Multi-tenant hooks for the starter's annotation-driven publish step.
 * Apps with more than one tenant implement this and provide it as a bean
 * to control which tenants get which {@code @RequiresApproval} published
 * definitions, with what rules.
 *
 * <p>Two common patterns:
 *
 * <pre>
 *  1. "All tenants share the same rules" — return one entry per tenant.
 *  2. "Per-tenant thresholds" — read the @RequiresApproval, then
 *     override the {@code amountThreshold} per tenant before publishing.
 * </pre>
 *
 * <p>The default implementation in the starter publishes the
 * {@code @RequiresApproval} definition for the configured
 * {@code default-tenant-id} only, and logs a warning for the
 * single-tenant assumption. Multi-tenant apps should supply their own
 * bean.
 */
public interface TenantDefinitionPublisher {

    /**
     * One published definition: the (tenant, documentType) it should be
     * published for, and the engine that should publish it.
     */
    record Entry(String tenantId,
                 Class<? extends WorkflowDocument> documentType,
                 DefaultWorkflowEngine<? extends WorkflowDocument> engine) { }

    /**
     * Return the list of (tenant, engine) pairs that should each receive
     * the {@code @RequiresApproval}-derived definition. The starter
     * publishes one definition per entry. Returning an empty list means
     * "don't auto-publish anything — the app will publish per-tenant
     * definitions explicitly via {@code engine.publishWorkflowDefinition(...)}".
     */
    List<Entry> tenantsToPublish();
}