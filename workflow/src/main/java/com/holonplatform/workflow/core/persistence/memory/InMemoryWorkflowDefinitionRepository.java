package com.holonplatform.workflow.core.persistence.memory;

import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory definition store. Keeps a per-(tenant, type) history of versions
 * so that documents pinned to old versions can still resolve their
 * definition after a republish. The {@code latest} map is the head of the
 * history; the {@code byVersion} map is the immutable log.
 */
public class InMemoryWorkflowDefinitionRepository implements WorkflowDefinitionRepository {

    private final Map<String, WorkflowDefinition> latest = new ConcurrentHashMap<>();
    private final Map<String, WorkflowDefinition> byVersion = new ConcurrentHashMap<>();

    @Override
    public WorkflowDefinition save(WorkflowDefinition definition) {
        long version = nextVersion(definition);
        WorkflowDefinition versioned = new WorkflowDefinition(
                definition.getTenantId(),
                definition.getDocumentType(),
                definition.isApprovalRequired(),
                definition.getStages(),
                version);
        latest.put(key(versioned.getTenantId(), versioned.getDocumentType()), versioned);
        byVersion.put(versioned.getTenantId() + '\u0000' + versioned.getDocumentType() + '\u0000' + version, versioned);
        return versioned;
    }

    @Override
    public Optional<WorkflowDefinition> findByTenantIdAndDocumentType(String tenantId, String documentType) {
        return Optional.ofNullable(latest.get(key(tenantId, documentType)));
    }

    @Override
    public Optional<WorkflowDefinition> findByVersion(String tenantId, String documentType, long version) {
        return Optional.ofNullable(byVersion.get(tenantId + '\u0000' + documentType + '\u0000' + version));
    }

    private long nextVersion(WorkflowDefinition definition) {
        // The caller supplied a version (e.g. when reading an existing row);
        // honor it. Otherwise, derive the next version from the latest row.
        if (definition.getVersion() > 1 || !findByTenantIdAndDocumentType(
                definition.getTenantId(), definition.getDocumentType()).isPresent()) {
            return definition.getVersion();
        }
        return findByTenantIdAndDocumentType(definition.getTenantId(), definition.getDocumentType())
                .get().getVersion() + 1;
    }

    private static String key(String tenantId, String documentType) {
        return tenantId + '\u0000' + documentType;
    }
}