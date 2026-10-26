package com.holonplatform.workflow.api;

import com.holonplatform.workflow.core.model.WorkflowState;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Contract implemented by any document that participates in a workflow.
 * <p>
 * {@code core.model.WorkflowDocument} is the abstract base class apps extend;
 * this interface is what the rest of the engine (rules, validators, the
 * executor) actually programs against, so alternative document
 * representations can be plugged in without extending the base class.
 */
public interface DocumentWorkflow {

    String getId();

    String getTenantId();

    String getDocumentType();

    String getDocumentNumber();

    WorkflowState getState();

    void setState(WorkflowState state);

    BigDecimal getAmount();

    String getCreatedBy();

    LocalDateTime getCreatedAt();
}
