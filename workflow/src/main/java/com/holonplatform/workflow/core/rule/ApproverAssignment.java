package com.holonplatform.workflow.core.rule;

import com.holonplatform.workflow.api.ApprovalRule;

import java.util.Optional;

/**
 * One required approver token produced by a matching rule
 * ({@code role:x}, {@code department:x}, {@code hierarchy:n:user} or a plain
 * user id), together with the rule that asked for it and that rule's
 * escalation policy.
 */
public record ApproverAssignment(String approver, String ruleName, Optional<ApprovalRule.EscalationRule> escalation) {
}
