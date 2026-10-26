package com.holonplatform.vaadin.flow.demo.data.entity;

import com.holonplatform.workflow.annotation.RequiresApproval;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Demo workflow document: a sales order that has to be approved before it can
 * be fulfilled.
 *
 * <p>It extends {@link WorkflowDocument}, which contributes the workflow columns
 * (state, stage, amount, tenant, timestamps, optimistic-lock version) as a JPA
 * {@code @MappedSuperclass}; only the order-specific columns are declared here.
 *
 * <p>The approval flow itself is declared with {@link RequiresApproval}: the
 * {@code holon-workflow-spring-boot} starter reads the annotation on context
 * refresh and publishes the matching
 * {@link com.holonplatform.workflow.core.model.WorkflowDefinition} for the
 * default tenant. Two stages — a manager signs off anything above 10 000 and is
 * escalated to a director after 7 days, then the director signs off
 * unconditionally.
 *
 * <p>The entity name must be the lower-cased simple class name, because that is
 * the {@code DataTarget} Holon derives for the bean and the JPA Datastore
 * resolves the target against the JPA entity name; the table name is free.
 */
@Entity(name = "workfloworder")
@Table(name = "wf_order",
        indexes = {
                @Index(name = "idx_wf_order_tenant_state", columnList = "tenant_id, state"),
                @Index(name = "idx_wf_order_tenant_creator", columnList = "tenant_id, created_by")
        })
@RequiresApproval(stages = {
        @RequiresApproval.Stage(amountThreshold = 10000, approverRole = "manager",
                timeoutDays = 7, escalationRole = "director"),
        @RequiresApproval.Stage(approverRole = "director")
})
public class WorkflowOrder extends WorkflowDocument {

    @Column(name = "customer_name", length = 120)
    private String customerName;

    @Column(name = "shipping_address", length = 240)
    private String shippingAddress;

    public WorkflowOrder() { /* JPA */ }

    public WorkflowOrder(String tenantId, String customerName, BigDecimal amount, String createdBy) {
        setTenantId(tenantId);
        setDocumentType("order");
        setTitle(customerName + " order");
        setAmount(amount);
        setCreatedBy(createdBy);
        this.customerName = customerName;
    }

    public String getCustomerName()                  { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getShippingAddress()                      { return shippingAddress; }
    public void setShippingAddress(String shippingAddress)  { this.shippingAddress = shippingAddress; }

    @Override
    public String toString() {
        return "WorkflowOrder[id=" + getId() + ", customer=" + customerName + ", state=" + getState() + "]";
    }
}
