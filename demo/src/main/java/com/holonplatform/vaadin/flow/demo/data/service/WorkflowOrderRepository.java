package com.holonplatform.vaadin.flow.demo.data.service;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.core.persistence.datastore.DatastoreWorkflowRepository;
import org.springframework.stereotype.Repository;

import java.time.Clock;

/**
 * Workflow repository for {@link WorkflowOrder}.
 *
 * <p>All persistence goes through the Holon {@link Datastore} — the base class
 * uses {@code BeanDatastoreHelper}, so there is no {@code EntityManager}, no
 * JPQL and no store-specific code here. The starter discovers this bean as a
 * {@link com.holonplatform.workflow.core.persistence.WorkflowRepository} and
 * builds a workflow engine around it.
 */
@Repository
public class WorkflowOrderRepository extends DatastoreWorkflowRepository<WorkflowOrder> {

    public WorkflowOrderRepository(Datastore datastore, DocumentNumberGenerator numberGenerator) {
        super(datastore, WorkflowOrder.class, numberGenerator, Clock.systemDefaultZone());
    }
}
