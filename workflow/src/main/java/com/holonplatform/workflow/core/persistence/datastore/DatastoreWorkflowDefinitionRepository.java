package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.holonplatform.workflow.exception.WorkflowConcurrencyException;

import java.util.Optional;
import java.util.UUID;

/**
 * Holon {@link Datastore}-backed definition store. Each save inserts a new row
 * with a bumped {@code definitionVersion}; old rows are kept indefinitely so
 * documents pinned to an older version can still resolve it. The "latest"
 * lookup finds the highest {@code definitionVersion} for the (tenant, type)
 * pair.
 */
public class DatastoreWorkflowDefinitionRepository implements WorkflowDefinitionRepository {

    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<String> DOCUMENT_TYPE = PathProperty.create("documentType", String.class);
    private static final PathProperty<Long> DEFINITION_VERSION =
            PathProperty.create("definitionVersion", Long.class);

    private final BeanDatastoreHelper<WorkflowDefinitionEntity> definitions;

    public DatastoreWorkflowDefinitionRepository(Datastore datastore) {
        this.definitions = BeanDatastoreHelper.of(datastore, WorkflowDefinitionEntity.class);
    }

    @Override
    public WorkflowDefinition save(WorkflowDefinition definition) {
        long nextVersion = currentMaxVersion(definition.getTenantId(), definition.getDocumentType()) + 1;
        WorkflowDefinition versioned = new WorkflowDefinition(
                definition.getTenantId(), definition.getDocumentType(),
                definition.isApprovalRequired(), definition.getStages(), nextVersion);
        try {
            definitions.insert(WorkflowDefinitionEntity.from(UUID.randomUUID().toString(), versioned));
            return versioned;
        } catch (RuntimeException e) {
            if (DatastoreSupport.isConstraintViolation(e) || DatastoreSupport.isConcurrencyFailure(e)) {
                // A concurrent caller claimed this version first. The caller should retry.
                throw new WorkflowConcurrencyException("Workflow definition was changed by someone else; retry", e);
            }
            throw e;
        }
    }

    @Override
    public Optional<WorkflowDefinition> findByTenantIdAndDocumentType(String tenantId, String documentType) {
        return definitions
                .findFirst(TENANT_ID.eq(tenantId).and(DOCUMENT_TYPE.eq(documentType)),
                        DEFINITION_VERSION.desc())
                .map(WorkflowDefinitionEntity::toModel);
    }

    @Override
    public Optional<WorkflowDefinition> findByVersion(String tenantId, String documentType, long version) {
        return definitions
                .findFirst(TENANT_ID.eq(tenantId)
                        .and(DOCUMENT_TYPE.eq(documentType))
                        .and(DEFINITION_VERSION.eq(version)))
                .map(WorkflowDefinitionEntity::toModel);
    }

    private long currentMaxVersion(String tenantId, String documentType) {
        return definitions
                .findFirst(TENANT_ID.eq(tenantId).and(DOCUMENT_TYPE.eq(documentType)),
                        DEFINITION_VERSION.desc())
                .map(WorkflowDefinitionEntity::getDefinitionVersion)
                .orElse(0L);
    }
}
