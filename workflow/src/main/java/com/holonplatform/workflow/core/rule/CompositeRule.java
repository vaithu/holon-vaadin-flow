package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowContext;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Combines multiple rules with AND / OR semantics. */
public final class CompositeRule implements ApprovalRule {

    public enum Operator { AND, OR }

    private final List<ApprovalRule> rules;
    private final Operator operator;
    private final EscalationRule escalationRule;

    public CompositeRule(Operator operator, List<ApprovalRule> rules) {
        this(operator, rules, null);
    }

    public CompositeRule(Operator operator, List<ApprovalRule> rules, EscalationRule escalationRule) {
        if (operator == null) {
            throw new IllegalArgumentException("CompositeRule requires an operator");
        }
        if (rules == null || rules.isEmpty()) {
            throw new IllegalArgumentException("CompositeRule requires at least one child rule");
        }
        this.operator = operator;
        this.rules = List.copyOf(rules);
        this.escalationRule = escalationRule;
    }

    public Operator getOperator() {
        return operator;
    }

    public List<ApprovalRule> getRules() {
        return rules;
    }

    @Override
    public String getName() {
        return "CompositeRule(" + operator + ")";
    }

    @Override
    public boolean matches(DocumentWorkflow document, WorkflowContext context) {
        return operator == Operator.AND
                ? rules.stream().allMatch(r -> r.matches(document, context))
                : rules.stream().anyMatch(r -> r.matches(document, context));
    }

    @Override
    public List<String> getRequiredApprovers(DocumentWorkflow document, WorkflowContext context) {
        Set<String> approvers = new LinkedHashSet<>();
        for (ApprovalRule rule : rules) {
            if (rule.matches(document, context)) {
                approvers.addAll(rule.getRequiredApprovers(document, context));
            }
        }
        return List.copyOf(approvers);
    }

    /** Fallback escalation for matched children that define none of their own. */
    @Override
    public Optional<EscalationRule> getEscalationRule() {
        return Optional.ofNullable(escalationRule);
    }
}
