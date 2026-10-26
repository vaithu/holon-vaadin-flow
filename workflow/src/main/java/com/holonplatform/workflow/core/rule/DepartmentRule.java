package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.List;
import java.util.Optional;

/**
 * Requires approval from a fixed department whenever the requester belongs
 * to a given department. Departments are read from the {@code WorkflowContext}
 * attribute {@code "department"}, which the app populates when it builds the
 * context (departments are app-defined, not modeled by this library).
 */
public final class DepartmentRule implements ApprovalRule {

    private static final String DEPARTMENT_ATTR = "department";

    private final String requesterDepartment;
    private final String approverDepartment;
    private final EscalationRule escalationRule;

    public DepartmentRule(String requesterDepartment, String approverDepartment) {
        this(requesterDepartment, approverDepartment, null);
    }

    public DepartmentRule(String requesterDepartment, String approverDepartment, EscalationRule escalationRule) {
        this.requesterDepartment = requesterDepartment;
        this.approverDepartment = approverDepartment;
        this.escalationRule = escalationRule;
    }

    @Override
    public String getName() {
        return "DepartmentRule";
    }

    @Override
    public boolean matches(DocumentWorkflow document, WorkflowContext context) {
        return requesterDepartment.equals(context.getAttribute(DEPARTMENT_ATTR));
    }

    @Override
    public List<String> getRequiredApprovers(DocumentWorkflow document, WorkflowContext context) {
        return List.of("department:" + approverDepartment);
    }

    @Override
    public Optional<EscalationRule> getEscalationRule() {
        return Optional.ofNullable(escalationRule);
    }
}
