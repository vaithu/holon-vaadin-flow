package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.ApprovalRuleSet;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.exception.ApprovalRuleException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Turns stored {@link RuleDefinition}s into live {@link ApprovalRule}s.
 * Apps add their own rule types with {@link #register}; a definition of
 * that type then works everywhere a built-in one does (storage, composites).
 */
public final class RuleFactory {

    private final Map<String, Function<Map<String, String>, ApprovalRule>> custom = new ConcurrentHashMap<>();

    public RuleFactory register(String type, Function<Map<String, String>, ApprovalRule> builder) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("rule type must not be blank");
        }
        custom.put(type, builder);
        return this;
    }

    public ApprovalRuleSet buildRuleSet(WorkflowDefinition definition) {
        ApprovalRuleSet set = new ApprovalRuleSet(definition.getTenantId());
        for (RuleDefinition rd : definition.allRules()) {
            set.addRule(build(rd));
        }
        return set;
    }

    public ApprovalRule build(RuleDefinition def) {
        ApprovalRule.EscalationRule escalation = escalationOf(def);
        return switch (def.getType()) {
            case RuleDefinition.AMOUNT -> new AmountBasedRule(
                    decimal(def, "threshold"), text(def, "approverRole"), escalation);
            case RuleDefinition.ROLE -> new RoleBasedRule(
                    text(def, "documentType"), text(def, "approverRole"), escalation);
            case RuleDefinition.DEPARTMENT -> new DepartmentRule(
                    text(def, "requesterDepartment"), text(def, "approverDepartment"), escalation);
            case RuleDefinition.HIERARCHY -> {
                int levels = integer(def, "levels");
                if (levels < 1) {
                    throw new ApprovalRuleException("hierarchy rule: 'levels' must be at least 1");
                }
                yield new HierarchyRule(levels, escalation);
            }
            case RuleDefinition.COMPOSITE -> {
                List<ApprovalRule> children = new ArrayList<>();
                for (RuleDefinition child : def.getChildren()) {
                    children.add(build(child));
                }
                CompositeRule.Operator op;
                try {
                    op = CompositeRule.Operator.valueOf(text(def, "operator").toUpperCase());
                } catch (IllegalArgumentException e) {
                    throw new ApprovalRuleException("composite rule: operator must be AND or OR");
                }
                if (children.isEmpty()) {
                    throw new ApprovalRuleException("composite rule needs at least one child");
                }
                yield new CompositeRule(op, children, escalation);
            }
            case RuleDefinition.ANY -> new AnyRule(text(def, "approverRole"), escalation);
            default -> {
                Function<Map<String, String>, ApprovalRule> builder = custom.get(def.getType());
                if (builder == null) {
                    throw new ApprovalRuleException("Unknown rule type '" + def.getType() + "'");
                }
                ApprovalRule rule = builder.apply(def.getParams());
                yield escalation == null || rule.getEscalationRule().isPresent() ? rule : new Escalating(rule, escalation);
            }
        };
    }

    private static ApprovalRule.EscalationRule escalationOf(RuleDefinition def) {
        if (def.getEscalationRole() == null || def.getEscalationRole().isBlank()) {
            return null;
        }
        // A rule with an escalation role must say how long. Use null = engine default; 0 is rejected
        // because it almost always means the author forgot to set the value.
        if (def.getEscalationDays() != null && def.getEscalationDays() <= 0) {
            throw new ApprovalRuleException(
                    def.getType() + " rule: escalationDays must be positive, was " + def.getEscalationDays());
        }
        int days = def.getEscalationDays() == null ? 0 : def.getEscalationDays();
        return new ApprovalRule.EscalationRule(days, def.getEscalationRole());
    }

    private static String text(RuleDefinition def, String key) {
        String v = def.getParams().get(key);
        if (v == null || v.isBlank()) {
            throw new ApprovalRuleException(def.getType() + " rule: missing parameter '" + key + "'");
        }
        return v;
    }

    private static BigDecimal decimal(RuleDefinition def, String key) {
        try {
            return new BigDecimal(text(def, key));
        } catch (NumberFormatException e) {
            throw new ApprovalRuleException(def.getType() + " rule: '" + key + "' is not a number");
        }
    }

    private static int integer(RuleDefinition def, String key) {
        try {
            return Integer.parseInt(text(def, key));
        } catch (NumberFormatException e) {
            throw new ApprovalRuleException(def.getType() + " rule: '" + key + "' is not an integer");
        }
    }

    /** Adds an escalation policy to an app-supplied rule that has none of its own. */
    private record Escalating(ApprovalRule delegate, EscalationRule escalation) implements ApprovalRule {
        @Override public String getName() { return delegate.getName(); }
        @Override public boolean matches(DocumentWorkflow d, WorkflowContext c) { return delegate.matches(d, c); }
        @Override public List<String> getRequiredApprovers(DocumentWorkflow d, WorkflowContext c) {
            return delegate.getRequiredApprovers(d, c);
        }
        @Override public Optional<EscalationRule> getEscalationRule() { return Optional.of(escalation); }
    }
}
