package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.List;
import java.util.Optional;

/**
 * Always matches; assigns the approver role. Useful as the last stage in a
 * chain when you need an approval step that doesn't gate on any document
 * property (e.g. "director signs off regardless of the amount").
 */
public final class AnyRule implements ApprovalRule {

    private final String approverRole;
    private final EscalationRule escalationRule;

    public AnyRule(String approverRole) {
        this(approverRole, null);
    }

    public AnyRule(String approverRole, EscalationRule escalationRule) {
        this.approverRole = approverRole;
        this.escalationRule = escalationRule;
    }

    @Override
    public String getName() { return "AnyRule"; }

    @Override
    public boolean matches(DocumentWorkflow document, WorkflowContext context) {
        return true;
    }

    @Override
    public List<String> getRequiredApprovers(DocumentWorkflow document, WorkflowContext context) {
        return List.of("role:" + approverRole);
    }

    @Override
    public Optional<EscalationRule> getEscalationRule() {
        return Optional.ofNullable(escalationRule);
    }
}
