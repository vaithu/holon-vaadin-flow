package com.holonplatform.workflow.core.persistence.memory;

import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.persistence.WorkflowTransitionRepository;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Append-only in-memory audit trail; history is returned in the order it was recorded. */
public class InMemoryWorkflowTransitionRepository implements WorkflowTransitionRepository {

    private final List<WorkflowTransition> store = new CopyOnWriteArrayList<>();

    @Override
    public WorkflowTransition save(WorkflowTransition transition) {
        store.add(transition);
        return transition;
    }

    @Override
    public List<WorkflowTransition> findByDocumentId(String tenantId, String documentId) {
        return store.stream()
                .filter(t -> t.getTenantId().equals(tenantId) && t.getDocumentId().equals(documentId))
                .toList();
    }
}
