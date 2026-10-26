package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.persistence.WorkflowTransitionRepository;

import java.util.List;
import java.util.stream.Stream;

/** Holon {@link Datastore}-backed, append-only audit trail. */
public class DatastoreWorkflowTransitionRepository implements WorkflowTransitionRepository {

    private static final PathProperty<Long> SEQ = PathProperty.create("seq", Long.class);
    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<String> DOCUMENT_ID = PathProperty.create("documentId", String.class);

    private final BeanDatastoreHelper<WorkflowTransitionEntity> transitions;

    public DatastoreWorkflowTransitionRepository(Datastore datastore) {
        this.transitions = BeanDatastoreHelper.of(datastore, WorkflowTransitionEntity.class);
    }

    @Override
    public WorkflowTransition save(WorkflowTransition transition) {
        transitions.insert(WorkflowTransitionEntity.from(transition));
        return transition;
    }

    @Override
    public List<WorkflowTransition> findByDocumentId(String tenantId, String documentId) {
        try (Stream<WorkflowTransitionEntity> s = transitions.findAll(
                TENANT_ID.eq(tenantId).and(DOCUMENT_ID.eq(documentId)), SEQ.asc())) {
            return s.map(WorkflowTransitionEntity::toModel).toList();
        }
    }
}
