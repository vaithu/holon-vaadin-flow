package com.holonplatform.workflow.core.persistence;

import com.holonplatform.workflow.core.model.WorkflowTransition;

import java.util.List;

public interface WorkflowTransitionRepository {

    WorkflowTransition save(WorkflowTransition transition);

    List<WorkflowTransition> findByDocumentId(String tenantId, String documentId);
}
