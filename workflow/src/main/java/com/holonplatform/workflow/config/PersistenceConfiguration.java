package com.holonplatform.workflow.config;

import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.persistence.ApprovalTaskRepository;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.persistence.WorkflowTransitionRepository;

/**
 * The four repositories a {@code DefaultWorkflowEngine} needs. Spring apps
 * expose these as beans; other apps implement it directly against any store
 * (JPA, Holon Datastore, MongoDB, ...).
 *
 * @param <T> the app's concrete {@code WorkflowDocument} type
 */
public interface PersistenceConfiguration<T extends WorkflowDocument> {

    WorkflowRepository<T> documentRepository();

    ApprovalTaskRepository approvalTaskRepository();

    WorkflowTransitionRepository transitionRepository();

    WorkflowDefinitionRepository definitionRepository();
}
