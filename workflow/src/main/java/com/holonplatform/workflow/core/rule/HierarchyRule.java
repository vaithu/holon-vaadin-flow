package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.List;
import java.util.Optional;

/**
 * Escalates approval a fixed number of levels up the org hierarchy from the
 * requester. Resolving "N levels up" to an actual user/role is app-specific
 * (org charts are not modeled by this library), so this rule always matches
 * and returns a placeholder approver token that the app's user/role
 * resolver is expected to interpret.
 */
public final class HierarchyRule implements ApprovalRule {

    private final int levels;
    private final EscalationRule escalationRule;

    public HierarchyRule(int levels) {
        this(levels, null);
    }

    public HierarchyRule(int levels, EscalationRule escalationRule) {
        this.levels = levels;
        this.escalationRule = escalationRule;
    }

    @Override
    public String getName() {
        return "HierarchyRule";
    }

    @Override
    public boolean matches(DocumentWorkflow document, WorkflowContext context) {
        return true;
    }

    @Override
    public List<String> getRequiredApprovers(DocumentWorkflow document, WorkflowContext context) {
        return List.of("hierarchy:" + levels + ":" + document.getCreatedBy());
    }

    public int getLevels() {
        return levels;
    }

    @Override
    public Optional<EscalationRule> getEscalationRule() {
        return Optional.ofNullable(escalationRule);
    }
}
