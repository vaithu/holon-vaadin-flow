package com.holonplatform.workflow.core.model;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Serializable, data-only description of an approval rule. This is what is
 * stored per tenant; {@code RuleFactory} turns it into a live
 * {@code ApprovalRule}. Keeping rules as data is what makes them
 * tenant-configurable and survive restarts.
 */
public final class RuleDefinition {

    public static final String AMOUNT = "amount";
    public static final String ROLE = "role";
    public static final String DEPARTMENT = "department";
    public static final String HIERARCHY = "hierarchy";
    public static final String COMPOSITE = "composite";
    public static final String ANY = "any";

    private final String type;
    private final Map<String, String> params;
    private final List<RuleDefinition> children;
    private final Integer escalationDays;
    private final String escalationRole;

    public RuleDefinition(String type, Map<String, String> params, List<RuleDefinition> children,
                           Integer escalationDays, String escalationRole) {
        this.type = Objects.requireNonNull(type, "type");
        this.params = params == null ? Map.of() : Map.copyOf(params);
        this.children = children == null ? List.of() : List.copyOf(children);
        this.escalationDays = escalationDays;
        this.escalationRole = escalationRole;
    }

    public static RuleDefinition amount(String threshold, String approverRole) {
        return new RuleDefinition(AMOUNT, Map.of("threshold", threshold, "approverRole", approverRole), null, null, null);
    }

    public static RuleDefinition role(String documentType, String approverRole) {
        return new RuleDefinition(ROLE, Map.of("documentType", documentType, "approverRole", approverRole), null, null, null);
    }

    public static RuleDefinition department(String requesterDepartment, String approverDepartment) {
        return new RuleDefinition(DEPARTMENT,
                Map.of("requesterDepartment", requesterDepartment, "approverDepartment", approverDepartment), null, null, null);
    }

    public static RuleDefinition hierarchy(int levels) {
        return new RuleDefinition(HIERARCHY, Map.of("levels", Integer.toString(levels)), null, null, null);
    }

    public static RuleDefinition composite(String operator, List<RuleDefinition> children) {
        return new RuleDefinition(COMPOSITE, Map.of("operator", operator), children, null, null);
    }

    /**
     * Always matches; assigns the approver role. Useful as the last stage
     * in a chain when you need an approval step that doesn't gate on any
     * document property.
     */
    public static RuleDefinition any(String approverRole) {
        return new RuleDefinition(ANY, Map.of("approverRole", approverRole), null, null, null);
    }

    /**
     * A rule of an app-registered type (see {@code RuleFactory#register}).
     */
    public static RuleDefinition custom(String type, Map<String, String> params) {
        return new RuleDefinition(type, params, null, null, null);
    }

    public RuleDefinition withEscalation(int days, String role) {
        return new RuleDefinition(type, params, children, days, role);
    }

    public String getType() { return type; }
    public Map<String, String> getParams() { return params; }
    public List<RuleDefinition> getChildren() { return children; }
    public Integer getEscalationDays() { return escalationDays; }
    public String getEscalationRole() { return escalationRole; }

    @Override
    public boolean equals(Object o) {
        return o instanceof RuleDefinition r && type.equals(r.type) && params.equals(r.params)
                && children.equals(r.children) && Objects.equals(escalationDays, r.escalationDays)
                && Objects.equals(escalationRole, r.escalationRole);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, params, children, escalationDays, escalationRole);
    }

    @Override
    public String toString() {
        return "RuleDefinition[" + type + params + (children.isEmpty() ? "" : " children=" + children) + "]";
    }
}