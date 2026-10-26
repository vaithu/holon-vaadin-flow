package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Requires approval when a document's amount exceeds a threshold. */
public final class AmountBasedRule implements ApprovalRule {

    private final BigDecimal threshold;
    private final String approverRole;
    private final EscalationRule escalationRule;

    public AmountBasedRule(BigDecimal threshold, String approverRole) {
        this(threshold, approverRole, null);
    }

    public AmountBasedRule(BigDecimal threshold, String approverRole, EscalationRule escalationRule) {
        this.threshold = threshold;
        this.approverRole = approverRole;
        this.escalationRule = escalationRule;
    }

    @Override
    public String getName() {
        return "AmountBasedRule";
    }

    @Override
    public boolean matches(DocumentWorkflow document, WorkflowContext context) {
        return document.getAmount() != null && document.getAmount().compareTo(threshold) > 0;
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
