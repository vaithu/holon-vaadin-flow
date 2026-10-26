package com.holonplatform.workflow.core.model;

import com.holonplatform.workflow.api.ApprovalRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The ordered, tenant-scoped collection of {@code ApprovalRule}s a
 * {@code WorkflowDefinition} is evaluated against. Rules are evaluated in
 * order; the first (or, when using a {@code CompositeRule}, the composed)
 * match determines the required approvers.
 */
public final class ApprovalRuleSet {

    private final String tenantId;
    private final List<ApprovalRule> rules = new ArrayList<>();

    public ApprovalRuleSet(String tenantId) {
        this.tenantId = tenantId;
    }

    public ApprovalRuleSet addRule(ApprovalRule rule) {
        rules.add(rule);
        return this;
    }

    public String getTenantId() {
        return tenantId;
    }

    public List<ApprovalRule> getRules() {
        return Collections.unmodifiableList(rules);
    }
}
