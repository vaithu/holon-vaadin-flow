package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.List;
import java.util.Optional;

/** Requires approval by a fixed role whenever a document is of a given type. */
public final class RoleBasedRule implements ApprovalRule {

    private final String documentType;
    private final String approverRole;
    private final EscalationRule escalationRule;

    public RoleBasedRule(String documentType, String approverRole) {
        this(documentType, approverRole, null);
    }

    public RoleBasedRule(String documentType, String approverRole, EscalationRule escalationRule) {
        this.documentType = documentType;
        this.approverRole = approverRole;
        this.escalationRule = escalationRule;
    }

    @Override
    public String getName() {
        return "RoleBasedRule";
    }

    @Override
    public boolean matches(DocumentWorkflow document, WorkflowContext context) {
        return documentType.equals(document.getDocumentType());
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
