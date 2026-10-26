package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.ApprovalRuleSet;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Evaluates a tenant's {@link ApprovalRuleSet} against a document. Every
 * matching rule contributes its required approvers; all of them must
 * approve. The same approver requested by two rules appears once (the first
 * rule's escalation policy wins).
 */
public final class ApprovalRuleEngine {

    public boolean requiresApproval(ApprovalRuleSet ruleSet, DocumentWorkflow document, WorkflowContext context) {
        return ruleSet.getRules().stream().anyMatch(rule -> rule.matches(document, context));
    }

    public List<ApproverAssignment> resolveAssignments(ApprovalRuleSet ruleSet, DocumentWorkflow document,
                                                        WorkflowContext context) {
        Map<String, ApproverAssignment> byApprover = new LinkedHashMap<>();
        for (ApprovalRule rule : ruleSet.getRules()) {
            collect(rule, Optional.empty(), document, context, byApprover);
        }
        return new ArrayList<>(byApprover.values());
    }

    private void collect(ApprovalRule rule, Optional<ApprovalRule.EscalationRule> inherited,
                          DocumentWorkflow document, WorkflowContext context,
                          Map<String, ApproverAssignment> out) {
        if (!rule.matches(document, context)) {
            return;
        }
        Optional<ApprovalRule.EscalationRule> escalation =
                rule.getEscalationRule().isPresent() ? rule.getEscalationRule() : inherited;
        if (rule instanceof CompositeRule composite) {
            // Flatten so each approver keeps the escalation policy of the child that asked for it.
            for (ApprovalRule child : composite.getRules()) {
                collect(child, escalation, document, context, out);
            }
            return;
        }
        for (String approver : rule.getRequiredApprovers(document, context)) {
            out.putIfAbsent(approver, new ApproverAssignment(approver, rule.getName(), escalation));
        }
    }
}
