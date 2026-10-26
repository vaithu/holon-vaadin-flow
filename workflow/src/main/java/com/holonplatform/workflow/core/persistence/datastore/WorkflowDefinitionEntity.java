package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.rule.RuleDefinitionCodec;
import com.holonplatform.workflow.core.rule.StageDefinitionCodec;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * One row per published version of a {@link WorkflowDefinition}. The
 * {@code (tenant_id, document_type, definition_version)} UNIQUE constraint
 * prevents two writes for the same version. Reading "the latest" is a query
 * for the highest {@code definition_version} for the (tenant, type) pair;
 * reading a pinned version is a lookup of the specific (tenant, type,
 * version) triple.
 */
@Entity(name = "workflowdefinitionentity")
@Table(name = "wf_definition",
        uniqueConstraints = @UniqueConstraint(name = "uq_wf_definition_tenant_type_version",
                columnNames = {"tenant_id", "document_type", "definition_version"}),
        indexes = {
                @Index(name = "ix_wf_definition_tenant_type", columnList = "tenant_id, document_type"),
                @Index(name = "ix_wf_definition_tenant_type_version",
                        columnList = "tenant_id, document_type, definition_version")
        })
public class WorkflowDefinitionEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "document_type", nullable = false, length = 100)
    private String documentType;

    @Column(name = "definition_version", nullable = false)
    private long definitionVersion;

    @Column(name = "approval_required", nullable = false)
    private boolean approvalRequired;

    @Column(name = "stages_json", columnDefinition = "text")
    private String stagesJson;

    /** Legacy v1.1 column; nullable once a v1.2 row is saved. */
    @Column(name = "rules_json", columnDefinition = "text")
    private String rulesJson;

    @Column(name = "version", nullable = false)
    private long version;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public WorkflowDefinitionEntity() {
    }

    public static WorkflowDefinitionEntity from(String id, WorkflowDefinition d) {
        WorkflowDefinitionEntity e = new WorkflowDefinitionEntity();
        e.id = id;
        e.tenantId = d.getTenantId();
        e.documentType = d.getDocumentType();
        e.definitionVersion = d.getVersion();
        e.approvalRequired = d.isApprovalRequired();
        e.stagesJson = d.getStages().isEmpty() ? null : StageDefinitionCodec.toJson(d.getStages());
        e.rulesJson = null;
        e.version = 0L;
        return e;
    }

    public WorkflowDefinition toModel() {
        if (stagesJson != null && !stagesJson.isBlank()) {
            return new WorkflowDefinition(tenantId, documentType, approvalRequired,
                    StageDefinitionCodec.fromJson(stagesJson), definitionVersion);
        }
        // Back-compat: read a v1.1 row, wrap its flat rules in a single "default" stage.
        List<RuleDefinition> rules = rulesJson == null || rulesJson.isBlank()
                ? List.of()
                : RuleDefinitionCodec.fromJson(rulesJson);
        return WorkflowDefinition.singleStage(tenantId, documentType, approvalRequired, rules);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }

    public long getDefinitionVersion() { return definitionVersion; }
    public void setDefinitionVersion(long definitionVersion) { this.definitionVersion = definitionVersion; }

    public boolean isApprovalRequired() { return approvalRequired; }
    public void setApprovalRequired(boolean approvalRequired) { this.approvalRequired = approvalRequired; }

    public String getStagesJson() { return stagesJson; }
    public void setStagesJson(String stagesJson) { this.stagesJson = stagesJson; }

    public String getRulesJson() { return rulesJson; }
    public void setRulesJson(String rulesJson) { this.rulesJson = rulesJson; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
