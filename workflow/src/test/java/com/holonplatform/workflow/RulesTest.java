package com.holonplatform.workflow;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.core.model.ApprovalRuleSet;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.rule.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {

    private final Env env = new Env();
    private final WorkflowContext ctx = new WorkflowContext(Env.T1, "alice");

    private Env.TestDoc doc(String type, String amount) {
        return env.draft(Env.T1, "alice", type, amount);
    }

    @Test
    void amountRuleIsStrictlyGreaterThanTheThreshold() {
        AmountBasedRule rule = new AmountBasedRule(new BigDecimal("10000"), "manager");
        assertFalse(rule.matches(doc("order", "9999.99"), ctx));
        assertFalse(rule.matches(doc("order", "10000"), ctx), "exactly the threshold does not require approval");
        assertFalse(rule.matches(doc("order", "10000.00"), ctx), "scale must not matter");
        assertTrue(rule.matches(doc("order", "10000.01"), ctx));
        assertEquals(List.of("role:manager"), rule.getRequiredApprovers(doc("order", "20000"), ctx));
    }

    @Test
    void amountRuleNeverMatchesADocumentWithoutAnAmount() {
        assertFalse(new AmountBasedRule(BigDecimal.ZERO, "manager").matches(doc("order", null), ctx));
    }

    @Test
    void roleRuleMatchesOnlyItsDocumentType() {
        RoleBasedRule rule = new RoleBasedRule("po", "finance");
        assertTrue(rule.matches(doc("po", "1"), ctx));
        assertFalse(rule.matches(doc("order", "1"), ctx));
        assertEquals(List.of("role:finance"), rule.getRequiredApprovers(doc("po", "1"), ctx));
    }

    @Test
    void departmentRuleUsesTheRequesterDepartmentFromContext() {
        DepartmentRule rule = new DepartmentRule("sales", "finance");
        assertTrue(rule.matches(doc("order", "1"), new WorkflowContext(Env.T1, "x").withAttribute("department", "sales")));
        assertFalse(rule.matches(doc("order", "1"), new WorkflowContext(Env.T1, "x").withAttribute("department", "hr")));
        assertFalse(rule.matches(doc("order", "1"), new WorkflowContext(Env.T1, "x")), "no department known => no match");
        assertEquals(List.of("department:finance"), rule.getRequiredApprovers(doc("order", "1"), ctx));
    }

    @Test
    void hierarchyRuleAsksForTheCreatorsManagerChain() {
        HierarchyRule rule = new HierarchyRule(2);
        assertTrue(rule.matches(doc("order", "1"), ctx));
        assertEquals(List.of("hierarchy:2:alice"), rule.getRequiredApprovers(doc("order", "1"), ctx));
        assertEquals(2, rule.getLevels());
    }

    @Test
    void compositeAndRequiresAllChildren() {
        ApprovalRule rule = new CompositeRule(CompositeRule.Operator.AND, List.of(
                new AmountBasedRule(new BigDecimal("10000"), "manager"), new RoleBasedRule("po", "finance")));
        assertTrue(rule.matches(doc("po", "20000"), ctx));
        assertFalse(rule.matches(doc("po", "5"), ctx));
        assertFalse(rule.matches(doc("order", "20000"), ctx));
        assertEquals(List.of("role:manager", "role:finance"), rule.getRequiredApprovers(doc("po", "20000"), ctx));
    }

    @Test
    void compositeOrRequiresAnyChildAndOnlyMatchedChildrenContributeApprovers() {
        ApprovalRule rule = new CompositeRule(CompositeRule.Operator.OR, List.of(
                new AmountBasedRule(new BigDecimal("10000"), "manager"), new RoleBasedRule("return", "finance")));
        assertTrue(rule.matches(doc("order", "20000"), ctx));
        assertTrue(rule.matches(doc("return", "5"), ctx));
        assertFalse(rule.matches(doc("order", "5"), ctx));
        assertEquals(List.of("role:finance"), rule.getRequiredApprovers(doc("return", "5"), ctx),
                "the unmatched amount child must not add its approver");
    }

    @Test
    void nestedCompositeFromTheSpecExample() {
        // (amount > 10000 AND type = po) OR (type = return)
        ApprovalRule rule = new CompositeRule(CompositeRule.Operator.OR, List.of(
                new CompositeRule(CompositeRule.Operator.AND, List.of(
                        new AmountBasedRule(new BigDecimal("10000"), "manager"), new RoleBasedRule("po", "finance"))),
                new RoleBasedRule("return", "manager")));
        assertTrue(rule.matches(doc("po", "50000"), ctx));
        assertFalse(rule.matches(doc("po", "50"), ctx));
        assertTrue(rule.matches(doc("return", "1"), ctx));
        assertFalse(rule.matches(doc("order", "50000"), ctx));
    }

    @Test
    void compositeRejectsNoChildrenAndNoOperator() {
        assertThrows(IllegalArgumentException.class, () -> new CompositeRule(CompositeRule.Operator.AND, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new CompositeRule(null, List.of(new HierarchyRule(1))));
    }

    @Test
    void ruleEngineMergesApproversFromAllMatchingRulesWithoutDuplicates() {
        ApprovalRuleSet set = new ApprovalRuleSet(Env.T1)
                .addRule(new AmountBasedRule(new BigDecimal("100"), "manager"))
                .addRule(new RoleBasedRule("po", "manager"))
                .addRule(new RoleBasedRule("po", "finance"));
        List<ApproverAssignment> out = new ApprovalRuleEngine().resolveAssignments(set, doc("po", "500"), ctx);
        assertEquals(List.of("role:manager", "role:finance"), out.stream().map(ApproverAssignment::approver).toList());
        assertEquals("AmountBasedRule", out.get(0).ruleName(), "first rule to ask wins the attribution");
    }

    @Test
    void ruleEngineKeepsEachChildsOwnEscalationInsideAComposite() {
        ApprovalRule composite = new CompositeRule(CompositeRule.Operator.AND, List.of(
                new AmountBasedRule(new BigDecimal("1"), "manager", new ApprovalRule.EscalationRule(2, "director")),
                new RoleBasedRule("po", "finance")),
                new ApprovalRule.EscalationRule(5, "cfo"));
        ApprovalRuleSet set = new ApprovalRuleSet(Env.T1).addRule(composite);
        List<ApproverAssignment> out = new ApprovalRuleEngine().resolveAssignments(set, doc("po", "10"), ctx);
        assertEquals(new ApprovalRule.EscalationRule(2, "director"), out.get(0).escalation().orElseThrow());
        assertEquals(new ApprovalRule.EscalationRule(5, "cfo"), out.get(1).escalation().orElseThrow(),
                "a child without its own policy inherits the composite's");
    }

    @Test
    void ruleEngineReportsWhetherApprovalIsRequiredAtAll() {
        ApprovalRuleSet set = new ApprovalRuleSet(Env.T1).addRule(new RoleBasedRule("po", "finance"));
        ApprovalRuleEngine engine = new ApprovalRuleEngine();
        assertTrue(engine.requiresApproval(set, doc("po", "1"), ctx));
        assertFalse(engine.requiresApproval(set, doc("order", "1"), ctx));
        assertTrue(engine.resolveAssignments(set, doc("order", "1"), ctx).isEmpty());
    }
}
