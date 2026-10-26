package com.holonplatform.workflow.api;

import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.List;
import java.util.Optional;

/**
 * A single, tenant-scoped rule that decides whether a document requires
 * approval and, if so, who must approve it. Rules are combined by
 * {@code core.rule.ApprovalRuleEngine} (directly, or via
 * {@code core.rule.CompositeRule} for AND/OR composition).
 */
public interface ApprovalRule {

    String getName();

    boolean matches(DocumentWorkflow document, WorkflowContext context);

    List<String> getRequiredApprovers(DocumentWorkflow document, WorkflowContext context);

    Optional<EscalationRule> getEscalationRule();

    /**
     * Escalation policy for a rule: if a required approval is not actioned
     * within {@code timeoutDays}, the task is reassigned to {@code escalateToRole}.
     */
    record EscalationRule(int timeoutDays, String escalateToRole) {
    }
}
