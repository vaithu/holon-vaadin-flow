package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.api.ApprovalRule;
import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.ApprovalRuleSet;
import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.holonplatform.workflow.core.rule.ApprovalRuleEngine;
import com.holonplatform.workflow.core.rule.ApproverAssignment;
import com.holonplatform.workflow.core.rule.RuleFactory;
import com.holonplatform.workflow.exception.ApprovalRuleException;
import com.holonplatform.workflow.exception.WorkflowDefinitionException;
import com.holonplatform.workflow.util.WorkflowUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Resolves which approval tasks a document needs at each stage. Pulls the
 * published definition from the repository, evaluates the stage's rules,
 * and turns every approver token into a concrete {@link TaskSpec}. Any
 * problem — no definition, a bad rule, a hierarchy that cannot be
 * resolved — surfaces here, so a failed operation leaves the document and
 * its tasks untouched.
 */
public class ApprovalResolver {

    /** A task to create: exactly one of assignedTo / assignedRole / assignedDepartment is set. */
    public record TaskSpec(String ruleName, String assignedTo, String assignedRole, String assignedDepartment,
                            Integer timeoutDays, String escalateToRole) {
    }

    private final WorkflowDefinitionRepository definitionRepository;
    private final RuleFactory ruleFactory;
    private final ApprovalRuleEngine ruleEngine = new ApprovalRuleEngine();
    private final ApproverDirectory directory;
    private final int defaultTimeoutDays;

    public ApprovalResolver(WorkflowDefinitionRepository definitionRepository, RuleFactory ruleFactory,
                             ApproverDirectory directory, int defaultTimeoutDays) {
        this.definitionRepository = definitionRepository;
        this.ruleFactory = ruleFactory;
        this.directory = directory;
        this.defaultTimeoutDays = defaultTimeoutDays;
    }

    /**
     * Look up the definition a document is bound to. If the document has a
     * pinned version (it was submitted at least once), returns that exact
     * version — even if a newer one has been published since. Otherwise
     * returns the latest published version.
     */
    public WorkflowDefinition requireDefinition(DocumentWorkflow document) {
        final Long pinned = (document instanceof com.holonplatform.workflow.core.model.WorkflowDocument wd)
                ? wd.getPinnedDefinitionVersion() : null;
        if (pinned != null) {
            return definitionRepository
                    .findByVersion(document.getTenantId(), document.getDocumentType(), pinned)
                    .orElseThrow(() -> new WorkflowDefinitionException(
                            "Document " + document.getId() + " is pinned to definition version "
                                    + pinned + " but that version is missing for tenant "
                                    + document.getTenantId() + " and document type "
                                    + document.getDocumentType()));
        }
        return definitionRepository
                .findByTenantIdAndDocumentType(document.getTenantId(), document.getDocumentType())
                .orElseThrow(() -> new WorkflowDefinitionException(
                        "No workflow definition published for tenant " + document.getTenantId()
                                + " and document type " + document.getDocumentType()));
    }

    /**
     * Compute the tasks to create for one stage. Stage-level escalation
     * overrides per-rule escalation if both are present (stage wins,
     * because the stage is what the operator reads).
     */
    public List<TaskSpec> planFor(ApprovalStage stage, DocumentWorkflow document, WorkflowContext context) {
        ApprovalRuleSet ruleSet = buildRuleSetFor(stage);
        List<TaskSpec> specs = new ArrayList<>();
        for (ApproverAssignment a : ruleEngine.resolveAssignments(ruleSet, document, context)) {
            specs.add(toSpec(a, document, stage));
        }
        return specs;
    }

    /** Validate a stage's rules up front. Rejects unknown types and bad parameters. */
    public ApprovalRuleSet buildRuleSetFor(ApprovalStage stage) {
        ApprovalRuleSet ruleSet = new ApprovalRuleSet(stage.getName());
        for (RuleDefinition def : stage.getRules()) {
            ruleSet.addRule(ruleFactory.build(def));
        }
        return ruleSet;
    }

    /** Back-compat: build a single rule set from a definition's flat list of rules. */
    public ApprovalRuleSet buildRuleSet(WorkflowDefinition definition) {
        ApprovalRuleSet ruleSet = new ApprovalRuleSet(definition.getTenantId());
        for (RuleDefinition def : definition.allRules()) {
            ruleSet.addRule(ruleFactory.build(def));
        }
        return ruleSet;
    }

    private TaskSpec toSpec(ApproverAssignment a, DocumentWorkflow document, ApprovalStage stage) {
        // Stage-level escalation overrides the rule's escalation.
        Integer timeout = null;
        String escalateTo = null;
        if (stage.getTimeoutDays() != null && stage.getEscalationRole() != null) {
            int days = stage.getTimeoutDays();
            if (days > 0) {
                timeout = days;
                escalateTo = stage.getEscalationRole();
            }
        } else {
            Optional<ApprovalRule.EscalationRule> esc = a.escalation();
            if (esc.isPresent()) {
                int days = esc.get().timeoutDays() > 0 ? esc.get().timeoutDays() : defaultTimeoutDays;
                if (days > 0) {
                    timeout = days;
                    escalateTo = esc.get().escalateToRole();
                }
            }
        }
        String token = a.approver();
        if (WorkflowUtils.isRoleToken(token)) {
            return new TaskSpec(a.ruleName(), null, token.substring("role:".length()), null, timeout, escalateTo);
        }
        if (WorkflowUtils.isDepartmentToken(token)) {
            return new TaskSpec(a.ruleName(), null, null, token.substring("department:".length()), timeout, escalateTo);
        }
        if (WorkflowUtils.isHierarchyToken(token)) {
            return new TaskSpec(a.ruleName(), resolveHierarchy(token, document), null, null, timeout, escalateTo);
        }
        return new TaskSpec(a.ruleName(), token, null, null, timeout, escalateTo);
    }

    /** {@code hierarchy:<levels>:<userId>} -> the user that many management levels above userId. */
    private String resolveHierarchy(String token, DocumentWorkflow document) {
        String[] parts = token.split(":", 3);
        int levels;
        try {
            levels = Integer.parseInt(parts[1]);
        } catch (RuntimeException e) {
            throw new ApprovalRuleException("Malformed hierarchy token '" + token + "'");
        }
        String current = parts[2];
        for (int i = 1; i <= levels; i++) {
            final String from = current;
            current = directory.managerOf(document.getTenantId(), from).orElseThrow(() ->
                    new ApprovalRuleException("Cannot resolve approver: '" + from + "' has no manager (needed "
                            + levels + " level(s) up from '" + parts[2] + "')"));
        }
        return current;
    }
}
