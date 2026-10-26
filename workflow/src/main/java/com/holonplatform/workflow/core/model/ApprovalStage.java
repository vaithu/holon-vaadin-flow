package com.holonplatform.workflow.core.model;

import java.util.List;
import java.util.Objects;

/**
 * One step in a sequential approval chain. A document with multiple stages
 * moves through them in order: every task in stage N must approve before
 * stage N+1's tasks are created. A document in stage 2 has zero stage-1
 * tasks; an approver of an earlier stage cannot act on a later stage and
 * vice versa.
 * <p>
 * A stage with no rules is a no-op step (the engine advances past it
 * without creating any task). Use this sparingly — the example use case is
 * "wait for an external system callback" which a future feature, not this
 * release, will support.
 * <p>
 * Per-stage escalation: when set, tasks in this stage that are not
 * actioned within {@code timeoutDays} are escalated to {@code escalationRole}
 * by the same {@code escalateOverdueTasks} mechanism as document-level
 * escalation. If a stage does not name an escalation role, its overdue
 * tasks are not escalated.
 */
public final class ApprovalStage {

    private final String name;
    private final List<RuleDefinition> rules;
    private final Integer timeoutDays;
    private final String escalationRole;

    public ApprovalStage(String name, List<RuleDefinition> rules) {
        this(name, rules, null, null);
    }

    public ApprovalStage(String name, List<RuleDefinition> rules,
                          Integer timeoutDays, String escalationRole) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("stage name must not be blank");
        }
        this.name = name;
        this.rules = rules == null ? List.of() : List.copyOf(rules);
        this.timeoutDays = timeoutDays;
        this.escalationRole = escalationRole;
    }

    public static ApprovalStage of(String name, List<RuleDefinition> rules) {
        return new ApprovalStage(name, rules);
    }

    public String getName() { return name; }
    public List<RuleDefinition> getRules() { return rules; }
    public Integer getTimeoutDays() { return timeoutDays; }
    public String getEscalationRole() { return escalationRole; }

    @Override
    public boolean equals(Object o) {
        return o instanceof ApprovalStage s
                && name.equals(s.name)
                && rules.equals(s.rules)
                && Objects.equals(timeoutDays, s.timeoutDays)
                && Objects.equals(escalationRole, s.escalationRole);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, rules, timeoutDays, escalationRole);
    }

    @Override
    public String toString() {
        return "ApprovalStage[" + name + " rules=" + rules.size() + "]";
    }
}
