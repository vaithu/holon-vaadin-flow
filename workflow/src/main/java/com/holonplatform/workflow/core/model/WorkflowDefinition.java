package com.holonplatform.workflow.core.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A published, tenant-scoped workflow configuration for a document type:
 * whether approval applies and the (data-only) stages the document must
 * pass through. Published via {@code WorkflowEngine#publishWorkflowDefinition}.
 * <p>
 * Single-stage definitions (one stage, whatever rules) are equivalent to
 * the v1.1 "all rules in one stage" model. Use {@link #singleStage} when
 * you don't need a chain.
 */
public final class WorkflowDefinition {

    /** Name used for the implicit stage when a definition is built from a single rule set. */
    public static final String DEFAULT_STAGE = "default";

    private final String tenantId;
    private final String documentType;
    private final boolean approvalRequired;
    private final List<ApprovalStage> stages;
    private final long version;

    public WorkflowDefinition(String tenantId, String documentType, boolean approvalRequired,
                               List<ApprovalStage> stages) {
        this(tenantId, documentType, approvalRequired, stages, 1L);
    }

    /**
     * Full constructor with explicit version. Versions are managed by the
     * engine and the repository: republishing a definition for the same
     * (tenant, documentType) bumps the version; in-flight documents are
     * pinned to the version that was active when they were submitted.
     */
    public WorkflowDefinition(String tenantId, String documentType, boolean approvalRequired,
                               List<ApprovalStage> stages, long version) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
        if (documentType == null || documentType.isBlank()) {
            throw new IllegalArgumentException("documentType must not be blank");
        }
        if (version < 1) {
            throw new IllegalArgumentException("version must be >= 1, was " + version);
        }
        this.tenantId = tenantId;
        this.documentType = documentType;
        this.approvalRequired = approvalRequired;
        this.stages = stages == null ? List.of() : List.copyOf(stages);
        this.version = version;
    }

    /**
     * Convenience: a definition with a single stage named {@link #DEFAULT_STAGE}
     * containing the supplied rules. Identical to wrapping the rules in
     * {@code List.of(new ApprovalStage(DEFAULT_STAGE, rules))}.
     */
    public static WorkflowDefinition singleStage(String tenantId, String documentType,
                                                   boolean approvalRequired, List<RuleDefinition> rules) {
        List<ApprovalStage> stages = (rules == null || rules.isEmpty())
                ? List.of()
                : List.of(new ApprovalStage(DEFAULT_STAGE, rules));
        return new WorkflowDefinition(tenantId, documentType, approvalRequired, stages);
    }

    public String getTenantId() { return tenantId; }
    public String getDocumentType() { return documentType; }
    public boolean isApprovalRequired() { return approvalRequired; }
    public List<ApprovalStage> getStages() { return stages; }
    public long getVersion() { return version; }

    /** Convenience: all rules across all stages, in stage order. */
    public List<RuleDefinition> allRules() {
        List<RuleDefinition> all = new ArrayList<>();
        for (ApprovalStage stage : stages) {
            all.addAll(stage.getRules());
        }
        return all;
    }

    public ApprovalStage findStage(String stageName) {
        for (ApprovalStage s : stages) {
            if (s.getName().equals(stageName)) {
                return s;
            }
        }
        return null;
    }
}
