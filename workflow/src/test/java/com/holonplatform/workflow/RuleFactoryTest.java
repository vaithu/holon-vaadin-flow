package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.rule.RuleFactory;
import com.holonplatform.workflow.exception.ApprovalRuleException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rule-validation rules. These run on every published definition and every
 * {@code RuleDefinition} handed to the engine, so the failure messages must
 * stay specific and the rejection must happen before anything is saved.
 */
class RuleFactoryTest {

    private final RuleFactory factory = new RuleFactory();

    @Test
    void escalationDaysOfZeroIsRejected() {
        ApprovalRuleException e = assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.amount("10000", "manager").withEscalation(0, "director")));
        assertTrue(e.getMessage().contains("positive"), e.getMessage());
    }

    @Test
    void escalationDaysNegativeIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.amount("10000", "manager").withEscalation(-1, "director")));
    }

    @Test
    void escalationDaysNullMeansUseTheEngineDefault() {
        // Sanity: null still parses (engine will substitute its defaultTimeoutDays).
        var rule = factory.build(RuleDefinition.amount("10000", "manager"));
        assertTrue(rule.getEscalationRule().isEmpty());
    }

    @Test
    void malformedCompositeOperatorIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.composite("NAND",
                        List.of(RuleDefinition.amount("1", "manager")))));
    }

    @Test
    void emptyCompositeIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.composite("AND", List.of())));
    }

    @Test
    void unknownCustomRuleTypeIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.custom("nope", Map.of())));
    }

    @Test
    void nonNumericAmountIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.amount("not-a-number", "manager")));
    }

    @Test
    void missingRequiredParameterIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.amount("10000", "")));
    }

    @Test
    void hierarchyLevelsZeroIsRejected() {
        assertThrows(ApprovalRuleException.class,
                () -> factory.build(RuleDefinition.hierarchy(0)));
    }
}
