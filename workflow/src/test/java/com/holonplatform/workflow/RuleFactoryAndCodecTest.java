package com.holonplatform.workflow;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.rule.*;
import com.holonplatform.workflow.exception.ApprovalRuleException;
import com.holonplatform.workflow.exception.WorkflowDefinitionException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RuleFactoryAndCodecTest {

    private final RuleFactory factory = new RuleFactory();
    private final Env env = new Env();
    private final WorkflowContext ctx = new WorkflowContext(Env.T1, "alice").withAttribute("department", "sales");

    @Test
    void buildsEveryBuiltInRuleTypeFromData() {
        assertInstanceOf(AmountBasedRule.class, factory.build(RuleDefinition.amount("10000.50", "manager")));
        assertInstanceOf(RoleBasedRule.class, factory.build(RuleDefinition.role("po", "finance")));
        assertInstanceOf(DepartmentRule.class, factory.build(RuleDefinition.department("sales", "finance")));
        assertInstanceOf(HierarchyRule.class, factory.build(RuleDefinition.hierarchy(2)));
        assertInstanceOf(CompositeRule.class, factory.build(RuleDefinition.composite("and", List.of(RuleDefinition.hierarchy(1)))));
    }

    @Test
    void builtRulesBehaveLikeHandConstructedOnes() {
        ApprovalRule amount = factory.build(RuleDefinition.amount("10000", "manager"));
        assertTrue(amount.matches(env.draft(Env.T1, "alice", "order", "10001"), ctx));
        assertFalse(amount.matches(env.draft(Env.T1, "alice", "order", "10000"), ctx));
    }

    @Test
    void escalationOnADefinitionReachesTheBuiltRule() {
        ApprovalRule rule = factory.build(RuleDefinition.amount("1", "manager").withEscalation(3, "director"));
        assertEquals(new ApprovalRule.EscalationRule(3, "director"), rule.getEscalationRule().orElseThrow());
        assertTrue(factory.build(RuleDefinition.amount("1", "manager")).getEscalationRule().isEmpty());
    }

    @Test
    void invalidDefinitionsAreRejectedWithAClearMessage() {
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.custom("nope", Map.of())));
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.amount("abc", "manager")));
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.custom("amount", Map.of("threshold", "1"))));
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.hierarchy(0)));
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.custom("hierarchy", Map.of("levels", "x"))));
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.composite("XOR", List.of(RuleDefinition.hierarchy(1)))));
        assertThrows(ApprovalRuleException.class, () -> factory.build(RuleDefinition.composite("AND", List.of())));
        ApprovalRuleException e = assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.custom("role", Map.of("documentType", "po"))));
        assertTrue(e.getMessage().contains("approverRole"), e.getMessage());
    }

    @Test
    void appRegisteredRulesWorkAndWorkInsideComposites() {
        factory.register("vip", params -> new com.holonplatform.workflow.api.ApprovalRule() {
            @Override public String getName() { return "vip"; }
            @Override public boolean matches(com.holonplatform.workflow.api.DocumentWorkflow d, WorkflowContext c) {
                return params.get("creator").equals(d.getCreatedBy());
            }
            @Override public List<String> getRequiredApprovers(com.holonplatform.workflow.api.DocumentWorkflow d, WorkflowContext c) {
                return List.of("role:" + params.get("role"));
            }
            @Override public java.util.Optional<EscalationRule> getEscalationRule() { return java.util.Optional.empty(); }
        });
        ApprovalRule rule = factory.build(RuleDefinition.composite("OR", List.of(
                RuleDefinition.custom("vip", Map.of("creator", "alice", "role", "ceo")).withEscalation(1, "board"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        assertTrue(rule.matches(d, ctx));
        ApprovalRule vip = factory.build(RuleDefinition.custom("vip", Map.of("creator", "alice", "role", "ceo")).withEscalation(1, "board"));
        assertEquals(new ApprovalRule.EscalationRule(1, "board"), vip.getEscalationRule().orElseThrow(),
                "escalation from the definition is applied to custom rules too");
    }

    // ---------------------------------------------------------------- codec

    @Test
    void codecRoundTripsEveryShape() {
        List<RuleDefinition> rules = List.of(
                RuleDefinition.amount("10000", "manager").withEscalation(2, "director"),
                RuleDefinition.role("po", "finance"),
                RuleDefinition.composite("OR", List.of(
                        RuleDefinition.department("sales", "finance"),
                        RuleDefinition.composite("AND", List.of(RuleDefinition.hierarchy(2), RuleDefinition.role("x", "y"))))),
                RuleDefinition.custom("vip", Map.of("a", "1", "b", "2")));
        assertEquals(rules, RuleDefinitionCodec.fromJson(RuleDefinitionCodec.toJson(rules)));
    }

    @Test
    void codecRoundTripsAwkwardStrings() {
        String awkward = "quote\" backslash\\ slash/ newline\n tab\t unicode \u00e9\u4e2d\u6587 emoji \ud83d\ude00 ctrl\u0001 end";
        List<RuleDefinition> rules = List.of(RuleDefinition.role(awkward, awkward));
        assertEquals(rules, RuleDefinitionCodec.fromJson(RuleDefinitionCodec.toJson(rules)));
    }

    @Test
    void codecOutputIsStableAndReadable() {
        assertEquals("[{\"type\":\"amount\",\"params\":{\"approverRole\":\"manager\",\"threshold\":\"10000\"},\"children\":[],"
                        + "\"escalationDays\":2,\"escalationRole\":\"director\"}]",
                RuleDefinitionCodec.toJson(List.of(RuleDefinition.amount("10000", "manager").withEscalation(2, "director"))));
        assertEquals("[]", RuleDefinitionCodec.toJson(List.of()));
    }

    @Test
    void codecAcceptsHandWrittenJsonWithWhitespaceAndMissingOptionalFields() {
        List<RuleDefinition> rules = RuleDefinitionCodec.fromJson(
                " [ { \"type\" : \"role\" , \"params\" : { \"documentType\":\"po\", \"approverRole\":\"finance\" } } ] ");
        assertEquals(List.of(RuleDefinition.role("po", "finance")), rules);
    }

    @Test
    void codecRejectsMalformedInput() {
        for (String bad : new String[]{"", "   ", "{", "[", "[{]", "[{\"type\":}]", "[{\"type\":\"a\"} x]", "[1]", "{\"type\":\"a\"}",
                "[{\"params\":{}}]", "[{\"type\":\"\"}]", "[{\"type\":\"a\",\"params\":{\"k\":1}}]",
                "[{\"type\":\"a\",\"escalationDays\":\"2\"}]", "[{\"type\":\"a\"}] trailing", "[\"unterminated]",
                "[{\"type\":\"a\\q\"}]", "[{\"type\":\"a\\u12\"}]", "[-]"}) {
            assertThrows(WorkflowDefinitionException.class, () -> RuleDefinitionCodec.fromJson(bad), "input: <" + bad + ">");
        }
        assertThrows(WorkflowDefinitionException.class, () -> RuleDefinitionCodec.fromJson(null));
    }
}
