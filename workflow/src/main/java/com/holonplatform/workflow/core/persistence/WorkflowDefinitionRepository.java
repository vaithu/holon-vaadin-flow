package com.holonplatform.workflow.core.persistence;

import com.holonplatform.workflow.core.model.WorkflowDefinition;

import java.util.Optional;

public interface WorkflowDefinitionRepository {

    WorkflowDefinition save(WorkflowDefinition definition);

    Optional<WorkflowDefinition> findByTenantIdAndDocumentType(String tenantId, String documentType);

    /**
     * Look up a specific historical version of a definition, by tenant, type,
     * and version. Used by the engine to honor a document's pinned version
     * even after the definition has been republished.
     */
    Optional<WorkflowDefinition> findByVersion(String tenantId, String documentType, long version);
}
